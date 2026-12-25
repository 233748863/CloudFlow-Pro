package com.cloudflow.hr.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.hr.domain.dto.OaBusinessTripSyncPayload;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrTimeRequest;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrTimeRequestMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/**
 * OA 出差审批同步 HR 考勤服务。
 * 将 OA 审批通过/取消的出差单幂等同步到 hr_time_request(BUSINESS_TRIP)，并重算对应区间日考勤与月考勤。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrBusinessTripSyncService {

    public static final String EVENT_TRIP_APPROVED = "OA_BUSINESS_TRIP_APPROVED";
    public static final String EVENT_TRIP_CANCELLED = "OA_BUSINESS_TRIP_CANCELLED";

    private static final String REQUEST_TYPE_TRIP = "BUSINESS_TRIP";
    private static final String SYNC_OPERATOR = "oa-trip-sync";

    private final HrEmployeeMapper employeeMapper;
    private final HrTimeRequestMapper timeRequestMapper;
    private final HrAttendanceBusinessService attendanceBusinessService;

    @Transactional(rollbackFor = Exception.class)
    public void onTripApproved(OaBusinessTripSyncPayload payload) {
        if (!isValidPayload(payload)) {
            log.warn("忽略缺少关键字段的OA出差通过事件: {}", payload);
            return;
        }
        HrEmployee employee = employeeMapper.selectActiveByUserId(payload.getTenantId(), payload.getUserId());
        if (employee == null) {
            log.warn("OA出差同步跳过：未找到关联员工档案，tenantId={}, userId={}, tripNo={}",
                    payload.getTenantId(), payload.getUserId(), payload.getTripNo());
            return;
        }
        LocalDate startDate = LocalDate.parse(payload.getStartDate());
        LocalDate endDate = LocalDate.parse(payload.getEndDate());
        if (endDate.isBefore(startDate)) {
            log.warn("OA出差同步跳过：结束日期早于开始日期，tripNo={}", payload.getTripNo());
            return;
        }
        String requestNo = resolveRequestNo(payload);
        LocalDateTime now = LocalDateTime.now();
        BigDecimal duration = payload.getTripDays() != null
                ? payload.getTripDays()
                : BigDecimal.valueOf(ChronoUnit.DAYS.between(startDate, endDate) + 1);
        String reason = StringUtils.hasText(payload.getDestination())
                ? "OA出差同步：" + payload.getDestination()
                : "OA出差同步";

        HrTimeRequest existing = timeRequestMapper.selectByRequestNo(payload.getTenantId(), requestNo, REQUEST_TYPE_TRIP);
        if (existing == null) {
            HrTimeRequest record = new HrTimeRequest();
            record.setTenantId(payload.getTenantId());
            record.setRequestNo(requestNo);
            record.setRequestType(REQUEST_TYPE_TRIP);
            record.setEmployeeId(employee.getId());
            record.setStartTime(startDate.atStartOfDay());
            record.setEndTime(endDate.atTime(LocalTime.MAX).withNano(0));
            record.setDuration(duration);
            record.setUnit("DAY");
            record.setReason(reason);
            record.setStatus("APPROVED");
            record.setDeleted(0);
            record.setVersion(0);
            record.setCreateBy(SYNC_OPERATOR);
            record.setUpdateBy(SYNC_OPERATOR);
            record.setCreateTime(now);
            record.setUpdateTime(now);
            timeRequestMapper.insert(record);
        } else {
            existing.setStartTime(startDate.atStartOfDay());
            existing.setEndTime(endDate.atTime(LocalTime.MAX).withNano(0));
            existing.setDuration(duration);
            existing.setReason(reason);
            existing.setStatus("APPROVED");
            existing.setUpdateBy(SYNC_OPERATOR);
            existing.setUpdateTime(now);
            timeRequestMapper.updateById(existing);
        }
        attendanceBusinessService.recalculate(employee.getId(), startDate, endDate, false);
        log.info("OA出差已同步至HR考勤: tripNo={}, employeeId={}, range=[{}, {}]",
                requestNo, employee.getId(), startDate, endDate);
    }

    @Audit(name = "取消同步OA出差考勤", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void onTripCancelled(OaBusinessTripSyncPayload payload) {
        if (!isValidPayload(payload)) {
            log.warn("忽略缺少关键字段的OA出差取消事件: {}", payload);
            return;
        }
        HrEmployee employee = employeeMapper.selectActiveByUserId(payload.getTenantId(), payload.getUserId());
        if (employee == null) {
            return;
        }
        String requestNo = resolveRequestNo(payload);
        HrTimeRequest existing = timeRequestMapper.selectByRequestNo(payload.getTenantId(), requestNo, REQUEST_TYPE_TRIP);
        if (existing != null && !"CANCELLED".equals(existing.getStatus())) {
            existing.setStatus("CANCELLED");
            existing.setUpdateBy(SYNC_OPERATOR);
            existing.setUpdateTime(LocalDateTime.now());
            timeRequestMapper.updateById(existing);
        }
        LocalDate startDate = LocalDate.parse(payload.getStartDate());
        LocalDate endDate = LocalDate.parse(payload.getEndDate());
        if (!endDate.isBefore(startDate)) {
            attendanceBusinessService.recalculate(employee.getId(), startDate, endDate, false);
        }
        log.info("OA出差取消已回滚HR考勤状态: tripNo={}, employeeId={}, range=[{}, {}]",
                requestNo, employee.getId(), startDate, endDate);
    }

    private boolean isValidPayload(OaBusinessTripSyncPayload payload) {
        return payload != null
                && payload.getTenantId() != null
                && payload.getUserId() != null
                && StringUtils.hasText(payload.getStartDate())
                && StringUtils.hasText(payload.getEndDate());
    }

    private String resolveRequestNo(OaBusinessTripSyncPayload payload) {
        return StringUtils.hasText(payload.getTripNo())
                ? payload.getTripNo()
                : "OATRIP-" + payload.getTripId();
    }
}
