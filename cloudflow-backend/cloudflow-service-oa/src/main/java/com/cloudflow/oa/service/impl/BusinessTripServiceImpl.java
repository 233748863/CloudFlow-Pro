package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BusinessTrip;
import com.cloudflow.oa.mapper.BusinessTripMapper;
import com.cloudflow.oa.service.IBusinessTripService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 出差申请 Service 实现类
 */
@Slf4j
@Service
public class BusinessTripServiceImpl extends ServiceImpl<BusinessTripMapper, BusinessTrip>
        implements IBusinessTripService {

    private static final String EVENT_TRIP_CANCELLED = "OA_BUSINESS_TRIP_CANCELLED";

    @Autowired
    private OaWorkflowBridgeService oaWorkflowBridgeService;

    @Autowired
    private OutboxPublisher outboxPublisher;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public IPage<BusinessTrip> queryPage(BusinessTrip query, int pageNum, int pageSize) {
        return baseMapper.selectPageByDataScope(new Page<>(pageNum, pageSize), query, DataScopeUtils.listScope());
    }

    @Override
    public String generateTripNo() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Integer maxSeq = baseMapper.getTodayMaxSeq();
        int nextSeq = (maxSeq == null ? 0 : maxSeq) + 1;
        return String.format("CC%s%04d", today, nextSeq);
    }

    @Override
    public BusinessTrip getAccessibleTrip(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("出差申请ID不能为空");
        }
        BusinessTrip trip = baseMapper.selectByIdWithDataScope(id, DataScopeUtils.listScope());
        if (trip == null) {
            throw new IllegalArgumentException("出差申请不存在或无权访问");
        }
        return trip;
    }

    @Override
    @Audit(name = "创建出差申请", spel = "#trip")
    @Transactional(rollbackFor = Exception.class)
    public boolean createTrip(BusinessTrip trip) {
        trip.setUserId(UserContext.getUserId());
        trip.setUserName(UserContext.getUserName());
        trip.setDeptId(UserContext.getDeptId());
        trip.setDeptName(UserContext.getDeptName());
        trip.setTenantId(requireTenantId());
        trip.setCreateBy(UserContext.getUserName());
        trip.setTripNo(generateTripNo());
        trip.setStatus("DRAFT");
        return save(trip);
    }

    @Override
    @Audit(name = "修改出差申请", spel = "#trip", oldVal = "@businessTripServiceImpl.getById(#trip.id)")
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTrip(BusinessTrip trip) {
        if (trip == null || trip.getId() == null) {
            throw new IllegalArgumentException("出差申请ID不能为空");
        }
        BusinessTrip existing = getAccessibleTrip(trip.getId());
        assertStatus(existing, Set.of("DRAFT", "REJECTED"), "当前状态不允许修改");
        trip.setTenantId(existing.getTenantId());
        trip.setUserId(existing.getUserId());
        trip.setUserName(existing.getUserName());
        trip.setDeptId(existing.getDeptId());
        trip.setDeptName(existing.getDeptName());
        trip.setTripNo(existing.getTripNo());
        trip.setStatus(existing.getStatus());
        trip.setDeleted(existing.getDeleted());
        trip.setCreateBy(existing.getCreateBy());
        trip.setCreateTime(existing.getCreateTime());
        trip.setUpdateBy(UserContext.getUserName());
        trip.setUpdateTime(LocalDateTime.now());
        return updateById(trip);
    }

    @Override
    @Audit(name = "删除出差申请", spel = "#ids", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTrips(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        Long tenantId = requireTenantId();
        String operator = UserContext.getUserName();
        LocalDateTime now = LocalDateTime.now();
        for (Long id : ids) {
            BusinessTrip existing = getAccessibleTrip(id);
            assertStatus(existing, Set.of("DRAFT", "REJECTED", "CANCELLED"), "当前状态不允许删除");
            int updated = baseMapper.softDeleteLocked(id, tenantId, existing.getVersion(), operator, now);
            if (updated <= 0) {
                throw new IllegalStateException("出差申请删除失败: " + id);
            }
        }
        return true;
    }

    @Override
    @Audit(name = "提交出差申请", spel = "#id")
    @Transactional(rollbackFor = Exception.class)
    public boolean submitTrip(Long id) {
        BusinessTrip trip = getById(id);
        if (trip == null) {
            return false;
        }
        DataScopeUtils.assertOwnership(trip, BusinessTrip::getUserId, "出差申请");
        assertStatus(trip, Set.of("DRAFT", "REJECTED"), "只有草稿或已驳回的出差申请可以提交");

        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        Map<String, Object> variables = new HashMap<>();
        variables.put("tripId", trip.getId());
        variables.put("tripNo", trip.getTripNo());
        variables.put("destination", trip.getDestination());
        variables.put("tripDays", trip.getTripDays());
        variables.put("estimatedCost", trip.getEstimatedCost());
        variables.put("userId", trip.getUserId());
        variables.put("userName", trip.getUserName());
        variables.put("startDate", trip.getStartDate() != null ? dateFormatter.format(trip.getStartDate()) : null);
        variables.put("endDate", trip.getEndDate() != null ? dateFormatter.format(trip.getEndDate()) : null);
        variables.put("transportType", trip.getTransportType());
        variables.put("reason", trip.getReason());
        variables.put("deptName", trip.getDeptName());

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.BUSINESS_TRIP,
                trip.getId(),
                trip.getTripNo(),
                "business_trip",
                variables);

        trip.setStatus("APPROVING");
        trip.setInstanceId(reservation);
        trip.setUpdateBy(UserContext.getUserName());
        trip.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(trip);
        if (!updated) {
            throw new IllegalStateException("出差申请提交失败，记录可能已被修改: " + id);
        }
        return true;
    }

    @Override
    @Audit(name = "取消出差申请", spel = "#id", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTrip(Long id) {
        BusinessTrip trip = getById(id);
        if (trip == null) {
            return false;
        }
        DataScopeUtils.assertOwnership(trip, BusinessTrip::getUserId, "出差申请");
        assertStatus(trip, Set.of("DRAFT", "APPROVING", "PENDING", "APPROVED"),
                "只有草稿、审批中或已通过的出差申请可以取消");

        String previousStatus = trip.getStatus();
        String instanceId = trip.getInstanceId();
        trip.setStatus("CANCELLED");
        trip.setUpdateBy(UserContext.getUserName());
        trip.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(trip);
        if (!updated) {
            throw new IllegalStateException("出差申请取消失败，记录可能已被修改: " + id);
        }
        if ("APPROVING".equals(previousStatus) || "PENDING".equals(previousStatus)) {
            oaWorkflowBridgeService.cancelWorkflow(
                    OaBusinessTypes.BUSINESS_TRIP,
                    trip.getId(),
                    instanceId,
                    "申请人取消出差申请");
        } else if ("APPROVED".equals(previousStatus)) {
            publishTripCancelledEvent(trip);
        }
        return true;
    }

    private void publishTripCancelledEvent(BusinessTrip trip) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tenantId", trip.getTenantId());
        payload.put("tripId", trip.getId());
        payload.put("tripNo", trip.getTripNo());
        payload.put("userId", trip.getUserId());
        payload.put("userName", trip.getUserName());
        payload.put("startDate", trip.getStartDate() != null ? trip.getStartDate().toString() : null);
        payload.put("endDate", trip.getEndDate() != null ? trip.getEndDate().toString() : null);
        payload.put("tripDays", trip.getTripDays());
        payload.put("destination", trip.getDestination());
        try {
            outboxPublisher.publish(BusinessEventEnvelope.builder()
                    .eventType(EVENT_TRIP_CANCELLED)
                    .sourceModule("cloudflow-oa")
                    .sourceId(trip.getId())
                    .tenantId(trip.getTenantId())
                    .payload(objectMapper.writeValueAsString(payload))
                    .build());
        } catch (Exception ex) {
            throw new IllegalStateException("出差取消事件写入发件箱失败，tripId=" + trip.getId(), ex);
        }
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        return tenantId;
    }

    private void assertStatus(BusinessTrip trip, Set<String> allowedStatuses, String message) {
        if (trip == null || trip.getStatus() == null || !allowedStatuses.contains(trip.getStatus())) {
            throw new IllegalArgumentException(message);
        }
    }
}
