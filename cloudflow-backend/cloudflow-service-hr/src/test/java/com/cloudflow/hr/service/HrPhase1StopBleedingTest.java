package com.cloudflow.hr.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.holiday.api.HolidayCalendarService;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrCompChange;
import com.cloudflow.hr.domain.entity.HrCompComponent;
import com.cloudflow.hr.domain.entity.HrCompStructure;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeComp;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.domain.entity.HrTaxProfile;
import com.cloudflow.hr.domain.entity.HrTaxSlab;
import com.cloudflow.hr.domain.entity.HrTaxSlabDetail;
import com.cloudflow.hr.mapper.HrAttendanceMonthlyMapper;
import com.cloudflow.hr.mapper.HrAttendanceRecordMapper;
import com.cloudflow.hr.mapper.HrBenefitSchemeMapper;
import com.cloudflow.hr.mapper.HrCompChangeMapper;
import com.cloudflow.hr.mapper.HrCompComponentMapper;
import com.cloudflow.hr.mapper.HrCompGradeMapper;
import com.cloudflow.hr.mapper.HrCompStructureMapper;
import com.cloudflow.hr.mapper.HrEmployeeBenefitMapper;
import com.cloudflow.hr.mapper.HrEmployeeCompMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrHMapper;
import com.cloudflow.hr.mapper.HrLeavePeriodMapper;
import com.cloudflow.hr.mapper.HrLeaveQuotaMapper;
import com.cloudflow.hr.mapper.HrLeaveTypeMapper;
import com.cloudflow.hr.mapper.HrOvertimeRequestMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchMapper;
import com.cloudflow.hr.mapper.HrPayrollCorrectionMapper;
import com.cloudflow.hr.mapper.HrPerformanceSalaryAdjustmentMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import com.cloudflow.hr.mapper.HrTaxDeductionMapper;
import com.cloudflow.hr.mapper.HrTaxProfileMapper;
import com.cloudflow.hr.mapper.HrTimeRequestMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HrPhase1StopBleedingTest {

    @AfterEach
    void cleanupContexts() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void readScopeFailsClosedWhenDsTypeIsNullForNormalUser() {
        HrEmployeeReadScope normalNull = HrEmployeeReadScope.from(false, null, 42L, "alice", List.of());
        assertFalse(normalNull.all());
        assertEquals(42L, normalNull.userId());

        HrEmployeeReadScope emptyClosed = HrEmployeeReadScope.from(false, null, null, null, List.of());
        assertFalse(emptyClosed.all());

        HrEmployeeReadScope privileged = HrEmployeeReadScope.from(true, null, 900001L, "superadmin", List.of());
        assertTrue(privileged.all());
    }

    @Test
    void attendanceQueryFailsClosedWhenDsTypeMissingForRegularUser() {
        HrAttendanceRecordMapper recordMapper = mock(HrAttendanceRecordMapper.class);
        SysConfigHelper configHelper = mock(SysConfigHelper.class);
        HrDomainGuardService guardService = mock(HrDomainGuardService.class);
        when(guardService.isPrivilegedUser()).thenReturn(false);
        when(recordMapper.selectAccessibleList(eq(100000L), any(), any())).thenReturn(List.of());

        TenantContext.setTenantId(100000L);
        UserContext.setUserId(88L);
        UserContext.setDsType(null);

        HrAttendanceRecordQueryService service = new HrAttendanceRecordQueryService(recordMapper, configHelper, guardService);
        service.list(new HrAttendanceCommonQueryDTO());

        ArgumentCaptor<HrEmployeeReadScope> scopeCaptor = ArgumentCaptor.forClass(HrEmployeeReadScope.class);
        verify(recordMapper).selectAccessibleList(eq(100000L), any(), scopeCaptor.capture());
        assertFalse(scopeCaptor.getValue().all());
        assertEquals(88L, scopeCaptor.getValue().userId());
    }

    @Test
    void effectiveCompChangeMaterializesNewEmployeeCompAndSyncsPerformanceAdjustment() {
        HrCompChangeMapper compChangeMapper = mock(HrCompChangeMapper.class);
        HrEmployeeCompMapper employeeCompMapper = mock(HrEmployeeCompMapper.class);
        HrPerformanceSalaryAdjustmentMapper perfAdjMapper = mock(HrPerformanceSalaryAdjustmentMapper.class);
        HrDomainGuardService guardService = mock(HrDomainGuardService.class);

        when(guardService.currentTenantId()).thenReturn(100000L);
        when(guardService.currentUserName()).thenReturn("hr_admin");

        HrCompChange change = new HrCompChange();
        change.setId(500L);
        change.setTenantId(100000L);
        change.setEmployeeId(200L);
        change.setChangeType("PERFORMANCE");
        change.setBeforeTotal(new BigDecimal("10000.00"));
        change.setAfterTotal(new BigDecimal("12000.00"));
        change.setChangeAmount(new BigDecimal("2000.00"));
        change.setEffectiveDate(LocalDate.of(2027, 1, 16));
        change.setStatus("APPROVED");
        change.setDeleted(0);
        when(compChangeMapper.selectById(500L)).thenReturn(change);

        HrEmployeeComp previousComp = new HrEmployeeComp();
        previousComp.setId(10L);
        previousComp.setTenantId(100000L);
        previousComp.setEmployeeId(200L);
        previousComp.setStructureId(1L);
        previousComp.setGradeId(2L);
        previousComp.setTotalSalary(new BigDecimal("10000.00"));
        previousComp.setComponentValues(Map.of("base_salary", new BigDecimal("8000.00"), "post_allowance", new BigDecimal("2000.00")));
        previousComp.setEffectiveDate(LocalDate.of(2026, 1, 1));
        previousComp.setStatus("ACTIVE");
        when(employeeCompMapper.selectEffectiveActiveTopN(100000L, 200L, LocalDate.of(2027, 1, 16), 1))
                .thenReturn(List.of(previousComp));

        HrCompensationConfigService service = new HrCompensationConfigService(
                mock(HrCompComponentMapper.class),
                mock(HrCompStructureMapper.class),
                mock(HrCompGradeMapper.class),
                employeeCompMapper,
                compChangeMapper,
                perfAdjMapper,
                mock(HrBenefitSchemeMapper.class),
                mock(HrEmployeeBenefitMapper.class),
                mock(HrTaxProfileMapper.class),
                mock(HrTaxDeductionMapper.class),
                mock(HrEmployeeMapper.class),
                mock(HrPositionMapper.class),
                guardService,
                mock(HrWorkflowBridgeService.class));

        service.changeCompChangeStatus(500L, "effective");

        ArgumentCaptor<HrEmployeeComp> insertedComp = ArgumentCaptor.forClass(HrEmployeeComp.class);
        verify(employeeCompMapper).insert(insertedComp.capture());
        assertEquals(new BigDecimal("12000.00"), insertedComp.getValue().getTotalSalary());
        assertEquals(LocalDate.of(2027, 1, 16), insertedComp.getValue().getEffectiveDate());
        assertEquals("ACTIVE", insertedComp.getValue().getStatus());
        verify(perfAdjMapper).updateStatusByCompChangeId(eq(100000L), eq(500L), eq("EFFECTIVE"), any());
    }

    @Test
    void midPeriodSalaryChangeProRatesAcrossSegmentsAndExcludesTaxExemptAllowance() throws Exception {
        TenantContext.setTenantId(100000L);
        UserContext.setRoles(Set.of("hr_admin"));

        HrRuleSupport support = mock(HrRuleSupport.class);
        HrPayrollConfigurationService configuration = mock(HrPayrollConfigurationService.class);
        HrEmployeeCompMapper compMapper = mock(HrEmployeeCompMapper.class);
        HrCompStructureMapper structureMapper = mock(HrCompStructureMapper.class);
        HrCompComponentMapper componentMapper = mock(HrCompComponentMapper.class);
        HrCompChangeMapper changeMapper = mock(HrCompChangeMapper.class);
        HrTaxProfileMapper profileMapper = mock(HrTaxProfileMapper.class);
        HrTaxDeductionMapper deductionMapper = mock(HrTaxDeductionMapper.class);
        HrSalarySlipMapper slipMapper = mock(HrSalarySlipMapper.class);
        HrPayrollCorrectionMapper correctionMapper = mock(HrPayrollCorrectionMapper.class);
        HrAttendanceRecordMapper attendanceMapper = mock(HrAttendanceRecordMapper.class);
        HrTimeRequestMapper requestMapper = mock(HrTimeRequestMapper.class);
        HolidayCalendarService calendarService = mock(HolidayCalendarService.class);
        HrHMapper hMapper = mock(HrHMapper.class);

        HrEmployee emp = new HrEmployee();
        emp.setId(300L);
        emp.setHireDate(LocalDate.of(2026, 1, 1));
        when(support.employee(300L)).thenReturn(emp);

        HrCompStructure structure = new HrCompStructure();
        structure.setId(1L);
        structure.setTenantId(100000L);
        structure.setStatus(1);
        structure.setComponentConfig(new ObjectMapper().readTree(
                "{\"payrollBasis\":{\"salaryBasis\":\"MONTHLY\",\"prorationBasis\":\"CALENDAR_DAYS\",\"benefitTiming\":\"FIRST_PAYROLL\"}}"));
        when(structureMapper.selectById(1L)).thenReturn(structure);

        // June 2027 has 30 calendar days: 15 days at 10,000 + 15 days at 12,000 = 11,000.00
        HrEmployeeComp oldComp = new HrEmployeeComp();
        oldComp.setId(1L);
        oldComp.setEmployeeId(300L);
        oldComp.setStructureId(1L);
        oldComp.setTotalSalary(new BigDecimal("10000.00"));
        oldComp.setEffectiveDate(LocalDate.of(2027, 1, 1));
        oldComp.setStatus("ACTIVE");

        HrEmployeeComp newComp = new HrEmployeeComp();
        newComp.setId(2L);
        newComp.setEmployeeId(300L);
        newComp.setStructureId(1L);
        newComp.setTotalSalary(new BigDecimal("12000.00"));
        newComp.setEffectiveDate(LocalDate.of(2027, 6, 16));
        newComp.setStatus("ACTIVE");

        when(compMapper.selectEffectiveActiveAsc(100000L, 300L, LocalDate.of(2027, 6, 30)))
                .thenReturn(List.of(oldComp, newComp));
        when(compMapper.selectEffectiveActiveTopN(eq(100000L), eq(300L), any(), eq(1)))
                .thenReturn(List.of(newComp));

        HrPayrollPeriod period = new HrPayrollPeriod();
        period.setPeriodId(99L);
        period.setStartDate(LocalDate.of(2027, 6, 1));
        period.setEndDate(LocalDate.of(2027, 6, 30));

        HrPayrollCalculationService calc = new HrPayrollCalculationService(
                mock(HrLeaveEncashmentComponentService.class),
                support,
                configuration,
                compMapper,
                structureMapper,
                componentMapper,
                changeMapper,
                profileMapper,
                deductionMapper,
                slipMapper,
                mock(HrPayrollBatchMapper.class),
                correctionMapper,
                attendanceMapper,
                mock(HrAttendanceMonthlyMapper.class),
                requestMapper,
                mock(HrLeaveTypeMapper.class),
                mock(HrLeavePeriodMapper.class),
                mock(HrLeaveQuotaMapper.class),
                calendarService,
                mock(HrLeaveDayCalculator.class),
                hMapper,
                mock(HrOvertimeRequestMapper.class),
                mock(HrHCipherService.class),
                mock(HrOvertimeTypeService.class),
                mock(HrAdvancePayrollService.class),
                mock(HrReferralBonusService.class),
                mock(HrCommissionService.class));

        HrPayrollCalculationService.PayrollBase base = calc.baseCompensation(newComp, period);
        assertEquals(new BigDecimal("11000.00"), base.gross());
        assertEquals(Boolean.TRUE, base.snapshot().get("segmentedProration"));

        // Verify tax-exempt variable bonus (taxable = 0) does NOT increase taxable income
        HrTaxProfile taxProfile = new HrTaxProfile();
        taxProfile.setTaxSlabId(7L);
        when(profileMapper.selectTaxProfileList(100000L, 300L, "ACTIVE")).thenReturn(List.of(taxProfile));
        HrTaxSlab slab = new HrTaxSlab();
        slab.setSlabId(7L);
        slab.setStatus("ACTIVE");
        slab.setThresholdAmount(new BigDecimal("5000.00"));
        slab.setEffectiveFrom(LocalDate.of(2020, 1, 1));
        when(configuration.slab(7L)).thenReturn(slab);
        when(configuration.details(7L)).thenReturn(sevenChinaBrackets());
        when(hMapper.pendingPayroll(100000L, 99L, 300L)).thenReturn(0L);
        when(slipMapper.selectNonCancelledOrderPeriodAsc(100000L, 300L)).thenReturn(List.of());
        when(correctionMapper.selectWithCorrectionSlipId(100000L)).thenReturn(List.of());
        when(deductionMapper.selectActiveApplicable(any(), any(), any(), any(), any())).thenReturn(List.of());
        when(attendanceMapper.selectEmployeeDates(any(), any(), any(), any())).thenReturn(List.of());
        when(requestMapper.selectApprovedOverlappingLeave(any(), any(), any(), any())).thenReturn(List.of());
        when(calendarService.isWorkday(any(), any())).thenAnswer(inv -> {
            LocalDate d = inv.getArgument(1);
            return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
        });

        HrCompComponent exemptComp = new HrCompComponent();
        exemptComp.setId(77L);
        exemptComp.setTenantId(100000L);
        exemptComp.setTaxable(0);
        when(componentMapper.selectById(77L)).thenReturn(exemptComp);

        HrCompChange exemptBonus = new HrCompChange();
        exemptBonus.setId(801L);
        exemptBonus.setEmployeeId(300L);
        exemptBonus.setChangeType("BONUS");
        exemptBonus.setSalaryComponentId(77L);
        exemptBonus.setChangeAmount(new BigDecimal("2000.00"));
        exemptBonus.setVersion(0);
        when(changeMapper.selectApprovedPayrollVariables(100000L, 300L, 99L, period.getStartDate(), period.getEndDate()))
                .thenReturn(List.of(exemptBonus));

        HrSalarySlip slip = new HrSalarySlip();
        slip.setEmployeeId(300L);
        slip.setPeriodMonth("2027-06");
        slip.setGrossTotal(base.gross());
        slip.setBenefitAmount(BigDecimal.ZERO);
        slip.setComponents(new ArrayList<>());

        calc.apply(slip, period, false);

        assertEquals(new BigDecimal("13000.00"), slip.getGrossTotal());
        // Taxable income excludes 2000 tax-exempt bonus and 6*5000=30000 cumulative threshold -> 0 taxable, 0 tax
        assertEquals(new BigDecimal("0.00"), slip.getTaxAmount());
        Map<String, Object> taxSnap = HrPayrollCalculationService.snapshot(slip);
        assertEquals(new BigDecimal("2000.00"), taxSnap.get("nonTaxableIncome"));
    }

    private List<HrTaxSlabDetail> sevenChinaBrackets() {
        return List.of(
                bracket(0, "36000", "0.03", "0"),
                bracket(36000, "144000", "0.10", "2520"),
                bracket(144000, "300000", "0.20", "16920"),
                bracket(300000, "420000", "0.25", "31920"),
                bracket(420000, "660000", "0.30", "52920"),
                bracket(660000, "960000", "0.35", "85920"),
                bracket(960000, null, "0.45", "181920"));
    }

    private HrTaxSlabDetail bracket(long from, String to, String rate, String quick) {
        HrTaxSlabDetail detail = new HrTaxSlabDetail();
        detail.setFromAmount(BigDecimal.valueOf(from));
        detail.setToAmount(to == null ? null : new BigDecimal(to));
        detail.setTaxRate(new BigDecimal(rate));
        detail.setQuickDeduction(new BigDecimal(quick));
        return detail;
    }
}
