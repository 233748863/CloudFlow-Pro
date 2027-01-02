package com.cloudflow.hr.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.holiday.api.HolidayCalendarService;
import com.cloudflow.common.holiday.mapper.HolidayResolverMapper;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.dto.HrAttendanceCheckinPayload;
import com.cloudflow.hr.domain.dto.HrAttendanceRulePayload;
import com.cloudflow.hr.domain.entity.HrAttendanceCheckin;
import com.cloudflow.hr.domain.entity.HrAttendanceRule;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrAttendanceCheckinMapper;
import com.cloudflow.hr.mapper.HrAttendanceMonthlyMapper;
import com.cloudflow.hr.mapper.HrAttendanceRecordMapper;
import com.cloudflow.hr.mapper.HrAttendanceRuleMapper;
import com.cloudflow.hr.mapper.HrScheduleAssignmentMapper;
import com.cloudflow.hr.mapper.HrShiftMapper;
import com.cloudflow.hr.mapper.HrTimeRequestMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 考勤定位围栏租户三态风控与打卡方式协议基本功能测试（V2-MOB-02）。
 */
class HrGeofencePolicyTest {

    private HrAttendanceCheckinMapper checkinMapper;
    private HrAttendanceRuleMapper ruleMapper;
    private HolidayResolverMapper resolverMapper;
    private HrRuleSupport support;
    private HrAttendancePhotoService attendancePhotos;
    private ObjectMapper objectMapper;
    private HrAttendanceBusinessService service;

    @BeforeEach
    void setUp() {
        checkinMapper = mock(HrAttendanceCheckinMapper.class);
        HrAttendanceRecordMapper recordMapper = mock(HrAttendanceRecordMapper.class);
        HrAttendanceMonthlyMapper monthlyMapper = mock(HrAttendanceMonthlyMapper.class);
        ruleMapper = mock(HrAttendanceRuleMapper.class);
        HrShiftMapper shiftMapper = mock(HrShiftMapper.class);
        HrScheduleAssignmentMapper scheduleMapper = mock(HrScheduleAssignmentMapper.class);
        HrOrgDirectoryService orgDirectoryService = mock(HrOrgDirectoryService.class);
        HrTimeRequestMapper timeRequestMapper = mock(HrTimeRequestMapper.class);
        HolidayCalendarService holidayCalendarService = mock(HolidayCalendarService.class);
        resolverMapper = mock(HolidayResolverMapper.class);
        support = mock(HrRuleSupport.class);
        HrRuleAsyncExecutor asyncExecutor = mock(HrRuleAsyncExecutor.class);
        HrDomainGuardService guardService = mock(HrDomainGuardService.class);
        objectMapper = new ObjectMapper();
        HrLeaveDayCalculator dayCalculator = mock(HrLeaveDayCalculator.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<HrOvertimeService> overtimeProvider = mock(ObjectProvider.class);
        HrHConfigurationGuard hGuard = mock(HrHConfigurationGuard.class);
        attendancePhotos = mock(HrAttendancePhotoService.class);

        when(support.locked(anyString(), any())).thenAnswer(inv -> {
            Supplier<Object> supplier = inv.getArgument(1);
            return supplier.get();
        });
        when(checkinMapper.selectDuplicateCheckin(any(), any(), any(), any(), any())).thenReturn(List.of());
        when(resolverMapper.selectAssignedShiftId(any(), any(), any())).thenReturn(null);
        when(checkinMapper.insert(any(HrAttendanceCheckin.class))).thenAnswer(inv -> {
            HrAttendanceCheckin row = inv.getArgument(0);
            row.setCheckinId(9001L);
            return 1;
        });

        service = new HrAttendanceBusinessService(
                checkinMapper, recordMapper, monthlyMapper, ruleMapper, shiftMapper, scheduleMapper,
                orgDirectoryService, timeRequestMapper, holidayCalendarService, resolverMapper,
                support, asyncExecutor, guardService, objectMapper, dayCalculator,
                overtimeProvider, hGuard, attendancePhotos);

        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(101L);
        UserContext.setUserName("tester");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        UserContext.clear();
    }

    @Test
    void checkMethodValidationAllowsWebAndGpsAndRejectsUnknown() {
        HrAttendanceRulePayload payload = new HrAttendanceRulePayload();
        payload.setCheckMethods(List.of("APP", "GPS", "WEB"));
        assertTrue(payload.hasValidCheckMethods());

        payload.setCheckMethods(List.of("WEB", "UNKNOWN_METHOD"));
        assertFalse(payload.hasValidCheckMethods());
    }

    @Test
    void saveRuleRejectsInvalidOutsidePolicy() throws Exception {
        HrAttendanceRulePayload payload = new HrAttendanceRulePayload();
        payload.setRuleName("严格围栏规则");
        payload.setConfigJson(objectMapper.readTree(
                "{\"geofence\":{\"latitude\":31.230416,\"longitude\":121.473701,\"radiusMeters\":300,\"outsidePolicy\":\"INVALID_MODE\"}}"));

        HrBusinessException ex = assertThrows(HrBusinessException.class, () -> service.saveRule(null, payload));
        assertEquals("INVALID_GEOFENCE_POLICY", ex.getCode());
    }

    @Test
    void geofenceThreeStatePoliciesEnforceAllowRemarkAndBlock() throws Exception {
        LocalDate today = LocalDate.of(2027, 1, 2);
        LocalDateTime punchTime = today.atTime(9, 0);
        when(resolverMapper.selectAssignedRuleId(10L, today, 100000L)).thenReturn(77L);

        // 1. 宽松策略（ALLOW_WITH_FLAG）：围栏外放行并标记 locationValidFlag = 0
        HrAttendanceRule allowRule = buildGeofenceRule("ALLOW_WITH_FLAG", false, false);
        when(ruleMapper.selectById(77L)).thenReturn(allowRule);
        HrAttendanceCheckinPayload outsideWeb = buildCheckin(10L, punchTime, "WEB", new BigDecimal("31.250000"), new BigDecimal("121.490000"), null, null);
        Long checkinId = service.checkin(outsideWeb);
        assertEquals(9001L, checkinId);
        ArgumentCaptor<HrAttendanceCheckin> captor = ArgumentCaptor.forClass(HrAttendanceCheckin.class);
        verify(checkinMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getLocationValidFlag());

        // 2. 外勤受控策略（REQUIRE_OUTSIDE_REMARK + 围栏外必拍照）
        HrAttendanceRule remarkRule = buildGeofenceRule("REQUIRE_OUTSIDE_REMARK", true, false);
        when(ruleMapper.selectById(77L)).thenReturn(remarkRule);

        HrAttendanceCheckinPayload noRemark = buildCheckin(10L, punchTime, "GPS", new BigDecimal("31.250000"), new BigDecimal("121.490000"), "外出", null);
        HrBusinessException remarkEx = assertThrows(HrBusinessException.class, () -> service.checkin(noRemark));
        assertEquals("OUTSIDE_REMARK_REQUIRED", remarkEx.getCode());

        HrAttendanceCheckinPayload noPhoto = buildCheckin(10L, punchTime, "GPS", new BigDecimal("31.250000"), new BigDecimal("121.490000"), "客户现场拜访签约", null);
        HrBusinessException photoEx = assertThrows(HrBusinessException.class, () -> service.checkin(noPhoto));
        assertEquals("OUTSIDE_PHOTO_REQUIRED", photoEx.getCode());

        HrAttendanceCheckinPayload validOutside = buildCheckin(10L, punchTime, "GPS", new BigDecimal("31.250000"), new BigDecimal("121.490000"), "客户现场拜访签约", 888L);
        assertEquals(9001L, service.checkin(validOutside));

        // 3. 严格管控策略（BLOCK）：围栏外拒绝，围栏内放行
        HrAttendanceRule blockRule = buildGeofenceRule("BLOCK", false, false);
        when(ruleMapper.selectById(77L)).thenReturn(blockRule);
        HrAttendanceCheckinPayload blockedOutside = buildCheckin(10L, punchTime, "GPS", new BigDecimal("31.250000"), new BigDecimal("121.490000"), "外勤", null);
        HrBusinessException blockEx = assertThrows(HrBusinessException.class, () -> service.checkin(blockedOutside));
        assertEquals("GEOFENCE_BLOCKED", blockEx.getCode());

        HrAttendanceCheckinPayload inside = buildCheckin(10L, punchTime, "GPS", new BigDecimal("31.230500"), new BigDecimal("121.473800"), null, null);
        assertEquals(9001L, service.checkin(inside));
    }

    private HrAttendanceRule buildGeofenceRule(String outsidePolicy, boolean requirePhotoWhenOutside, boolean requirePhotoAlways) throws Exception {
        HrAttendanceRule rule = new HrAttendanceRule();
        rule.setId(77L);
        rule.setTenantId(100000L);
        rule.setRuleName("移动端测试围栏");
        rule.setCheckMethods(List.of("APP", "GPS", "WEB"));
        rule.setConfigJson(objectMapper.readTree(
                "{\"geofence\":{\"latitude\":31.230416,\"longitude\":121.473701,\"radiusMeters\":300,"
                        + "\"outsidePolicy\":\"" + outsidePolicy + "\","
                        + "\"requirePhotoWhenOutside\":" + requirePhotoWhenOutside + ","
                        + "\"requirePhotoAlways\":" + requirePhotoAlways + "}}"));
        return rule;
    }

    private HrAttendanceCheckinPayload buildCheckin(
            Long employeeId, LocalDateTime checkTime, String checkMethod,
            BigDecimal lat, BigDecimal lon, String remark, Long photoFileId) {
        HrAttendanceCheckinPayload payload = new HrAttendanceCheckinPayload();
        payload.setEmployeeId(employeeId);
        payload.setLogType("IN");
        payload.setCheckTime(checkTime);
        payload.setCheckMethod(checkMethod);
        payload.setLatitude(lat);
        payload.setLongitude(lon);
        payload.setRemark(remark);
        payload.setPhotoFileId(photoFileId);
        return payload;
    }
}
