package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmFieldCheckin;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmFieldCheckinMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * CRM 移动端结构化外勤拜访签到服务（GPS 距离核验 + 自动同步客户 360 互动时间轴）。
 */
@Service
@RequiredArgsConstructor
public class CrmFieldCheckinService {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final int DEFAULT_GEOFENCE_RADIUS_METERS = 500;
    private static final Set<String> VALID_VISIT_TYPES = Set.of("ONSITE_DEMO", "CONTRACT_SIGN", "AFTER_SALES", "ROUTINE");

    private final CrmFieldCheckinMapper checkinMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmActivityMapper activityMapper;

    public record FieldCheckinCreateRequest(
            Long customerId,
            Long opportunityId,
            String visitType,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal targetLatitude,
            BigDecimal targetLongitude,
            String address,
            String photoUrl,
            String visitSummary,
            String nextStep) implements Serializable {
    }

    public record FieldCheckinVO(
            Long checkinId,
            Long customerId,
            String customerName,
            Long opportunityId,
            Long userId,
            String userName,
            String visitType,
            BigDecimal latitude,
            BigDecimal longitude,
            String address,
            Integer distanceMeters,
            boolean geofenceValid,
            String photoUrl,
            String visitSummary,
            String nextStep,
            LocalDateTime checkinTime) implements Serializable {
    }

    @Transactional(rollbackFor = Exception.class)
    public FieldCheckinVO createCheckin(FieldCheckinCreateRequest req) {
        if (req == null || req.customerId() == null || req.latitude() == null || req.longitude() == null) {
            throw new ServiceException("客户 ID 与签到经纬度不能为空", 400);
        }
        Long tid = resolveTenantId();
        CrmCustomer customer = customerMapper.selectById(req.customerId());
        if (customer == null || !tid.equals(customer.getTenantId()) || Integer.valueOf(1).equals(customer.getDeleted())) {
            throw new ServiceException("目标客户不存在", 404);
        }
        String visitType = req.visitType() == null ? "ROUTINE" : req.visitType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_VISIT_TYPES.contains(visitType)) {
            visitType = "ROUTINE";
        }
        Integer distance = null;
        boolean validFence = true;
        if (req.targetLatitude() != null && req.targetLongitude() != null) {
            distance = haversineMeters(
                    req.latitude().doubleValue(), req.longitude().doubleValue(),
                    req.targetLatitude().doubleValue(), req.targetLongitude().doubleValue());
            validFence = distance <= DEFAULT_GEOFENCE_RADIUS_METERS;
        }
        Long uid = UserContext.getUserId() == null ? 1L : UserContext.getUserId();
        String uname = StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "sales";
        LocalDateTime now = LocalDateTime.now();

        CrmFieldCheckin entity = new CrmFieldCheckin();
        entity.setTenantId(tid);
        entity.setCustomerId(customer.getCustomerId());
        entity.setCustomerName(customer.getCustomerName());
        entity.setOpportunityId(req.opportunityId());
        entity.setUserId(uid);
        entity.setUserName(uname);
        entity.setVisitType(visitType);
        entity.setLatitude(req.latitude());
        entity.setLongitude(req.longitude());
        entity.setAddress(req.address());
        entity.setDistanceMeters(distance);
        entity.setGeofenceValidFlag(validFence ? 1 : 0);
        entity.setPhotoUrl(req.photoUrl());
        entity.setVisitSummary(req.visitSummary());
        entity.setNextStep(req.nextStep());
        entity.setCheckinTime(now);
        entity.setCreateBy(uname);
        entity.setCreateTime(now);
        checkinMapper.insertCheckin(entity);

        // 同步写入结构化客户互动时间轴，替代原始文本备注
        CrmActivity activity = new CrmActivity();
        activity.setTenantId(tid);
        activity.setActivityNo("FC-" + System.currentTimeMillis());
        activity.setActivityType("VISIT");
        activity.setSubject("外勤现场签到[" + visitType + "]-" + customer.getCustomerName());
        activity.setDescription(req.visitSummary());
        activity.setLocation(req.address());
        activity.setResultSummary(req.visitSummary());
        activity.setNextAction(req.nextStep());
        activity.setStatus("COMPLETED");
        activity.setStartTime(now);
        activity.setEndTime(now);
        activity.setCompleteTime(now);
        activity.setBizType(req.opportunityId() != null ? "OPPORTUNITY" : "CUSTOMER");
        activity.setBizId(req.opportunityId() != null ? req.opportunityId() : customer.getCustomerId());
        activity.setCustomerId(customer.getCustomerId());
        activity.setCustomerName(customer.getCustomerName());
        activity.setOwnerId(uid);
        activity.setOwnerName(uname);
        activity.setAttachmentUrl(req.photoUrl());
        activity.setInternalOnly(0);
        activity.setDeleted(0);
        activity.setVersion(0);
        activity.setCreateBy(uname);
        activity.setUpdateBy(uname);
        activity.setCreateTime(now);
        activity.setUpdateTime(now);
        activityMapper.insert(activity);

        return toVO(entity);
    }

    public List<FieldCheckinVO> listCheckins(Long customerId, Long userId) {
        List<CrmFieldCheckin> rows = checkinMapper.selectCheckins(resolveTenantId(), customerId, userId, 100);
        return rows == null ? List.of() : rows.stream().map(CrmFieldCheckinService::toVO).toList();
    }

    public static int haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return (int) Math.round(EARTH_RADIUS_METERS * c);
    }

    private Long resolveTenantId() {
        Long tid = TenantContext.getTenantId();
        if (tid != null && tid > 0) return tid;
        tid = UserContext.getTenantId();
        return tid == null ? 100000L : tid;
    }

    private static FieldCheckinVO toVO(CrmFieldCheckin e) {
        return new FieldCheckinVO(
                e.getCheckinId(), e.getCustomerId(), e.getCustomerName(), e.getOpportunityId(),
                e.getUserId(), e.getUserName(), e.getVisitType(), e.getLatitude(), e.getLongitude(),
                e.getAddress(), e.getDistanceMeters(), Integer.valueOf(1).equals(e.getGeofenceValidFlag()),
                e.getPhotoUrl(), e.getVisitSummary(), e.getNextStep(), e.getCheckinTime());
    }
}
