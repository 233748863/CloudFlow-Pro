package com.cloudflow.hr.payrollaudit;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.domain.entity.HrPayrollBatchEmployee;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBankCardMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchEmployeeMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchMapper;
import com.cloudflow.hr.mapper.HrPayrollPeriodMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import com.cloudflow.hr.payrollaudit.entity.HrPayrollVarianceAudit;
import com.cloudflow.hr.payrollaudit.entity.HrPayrollVarianceItem;
import com.cloudflow.hr.payrollaudit.mapper.HrPayrollVarianceAuditMapper;
import com.cloudflow.hr.payrollaudit.mapper.HrPayrollVarianceItemMapper;
import com.cloudflow.hr.payrollaudit.service.HrPayrollVarianceAuditService;
import com.cloudflow.hr.payrollaudit.service.PayrollAttributionCalculator;
import com.cloudflow.hr.payrollaudit.vo.PayrollAttributionLineVO;
import com.cloudflow.hr.payrollaudit.vo.PayrollVarianceAuditVO;
import com.cloudflow.hr.payrollaudit.vo.PayrollVarianceItemVO;
import com.cloudflow.hr.service.HrOrgDirectoryService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * V2-HR-05 发薪前环比异常波动自动审计与确定性归因穿透单元测试。
 */
class HrPayrollVarianceAuditServiceTest {

    private static final Long TENANT_ID = 100000L;
    private static final Long PREV_BATCH_ID = 2001L;
    private static final Long CURR_BATCH_ID = 2002L;
    private static final Long CURR_PERIOD_ID = 3002L;

    private HrPayrollVarianceAuditMapper auditMapper;
    private HrPayrollVarianceItemMapper itemMapper;
    private HrPayrollBatchMapper batchMapper;
    private HrPayrollBatchEmployeeMapper batchEmployeeMapper;
    private HrSalarySlipMapper salarySlipMapper;
    private HrPayrollPeriodMapper periodMapper;
    private HrBankCardMapper bankCardMapper;
    private HrEmployeeMapper employeeMapper;
    private HrOrgDirectoryService orgDirectoryService;
    private HrRuleSupport ruleSupport;
    private ObjectMapper objectMapper;
    private HrPayrollVarianceAuditService service;

    @BeforeEach
    void setUp() {
        auditMapper = mock(HrPayrollVarianceAuditMapper.class);
        itemMapper = mock(HrPayrollVarianceItemMapper.class);
        batchMapper = mock(HrPayrollBatchMapper.class);
        batchEmployeeMapper = mock(HrPayrollBatchEmployeeMapper.class);
        salarySlipMapper = mock(HrSalarySlipMapper.class);
        periodMapper = mock(HrPayrollPeriodMapper.class);
        bankCardMapper = mock(HrBankCardMapper.class);
        employeeMapper = mock(HrEmployeeMapper.class);
        orgDirectoryService = mock(HrOrgDirectoryService.class);
        ruleSupport = mock(HrRuleSupport.class);
        objectMapper = new ObjectMapper();

        service = new HrPayrollVarianceAuditService(
                auditMapper,
                itemMapper,
                batchMapper,
                batchEmployeeMapper,
                salarySlipMapper,
                periodMapper,
                bankCardMapper,
                employeeMapper,
                orgDirectoryService,
                ruleSupport,
                objectMapper
        );

        TenantContext.setTenantId(TENANT_ID);
        UserContext.setTenantId(TENANT_ID);
        UserContext.setUserId(4L);
        UserContext.setUserName("zhao_hr");
        UserContext.setDsType(0);

        when(ruleSupport.accessibleEmployeeIds(anyCollection())).thenAnswer(invocation -> {
            Collection<Long> ids = invocation.getArgument(0);
            return new LinkedHashSet<>(ids);
        });
        when(auditMapper.selectDuplicatePeriodMonthEmployeeIds(eq(TENANT_ID), eq(CURR_BATCH_ID), anyString(), anyCollection()))
                .thenReturn(List.of());
        when(orgDirectoryService.findDeptNames(eq(TENANT_ID), anyCollection()))
                .thenReturn(Map.of(101L, "研发部", 102L, "财务部"));

        AtomicLong auditSeq = new AtomicLong(500L);
        doAnswer(invocation -> {
            HrPayrollVarianceAudit entity = invocation.getArgument(0);
            if (entity.getAuditId() == null) {
                entity.setAuditId(auditSeq.incrementAndGet());
            }
            return 1;
        }).when(auditMapper).insert(any(HrPayrollVarianceAudit.class));

        AtomicLong itemSeq = new AtomicLong(800L);
        doAnswer(invocation -> {
            HrPayrollVarianceItem entity = invocation.getArgument(0);
            if (entity.getItemId() == null) {
                entity.setItemId(itemSeq.incrementAndGet());
            }
            return 1;
        }).when(itemMapper).insert(any(HrPayrollVarianceItem.class));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void negativeNetSalaryAndMissingBankCardTriggerBlockerAndBlockSubmit() {
        setupBatchAndPeriod();
        HrPayrollBatch baseline = sampleBatch(PREV_BATCH_ID, "PAY-2026-05", "PAID");
        when(auditMapper.selectLatestBaselineBatch(
                eq(TENANT_ID), eq(CURR_BATCH_ID), nullable(LocalDate.class), nullable(LocalDate.class)))
                .thenReturn(baseline);

        // 员工 101：实发为负 (-500.00)，有银行卡 -> BLOCKER
        // 员工 102：实发正常 (10000.00)，但缺失有效银行卡 -> BLOCKER
        HrPayrollBatchEmployee empRow1 = sampleBatchEmployee(101L, "张三", "SUCCESS", 9001L);
        HrPayrollBatchEmployee empRow2 = sampleBatchEmployee(102L, "李四", "SUCCESS", 9002L);
        when(batchEmployeeMapper.selectByBatchIdOrderEmployeeAsc(TENANT_ID, CURR_BATCH_ID))
                .thenReturn(List.of(empRow1, empRow2));

        HrSalarySlip prev1 = sampleSlip(8001L, PREV_BATCH_ID, 101L, "2026-05",
                "12000.00", "1500.00", "200.00", "1700.00", "10300.00", null);
        HrSalarySlip prev2 = sampleSlip(8002L, PREV_BATCH_ID, 102L, "2026-05",
                "12000.00", "1500.00", "500.00", "2000.00", "10000.00", null);
        when(salarySlipMapper.selectActiveByBatchId(TENANT_ID, PREV_BATCH_ID)).thenReturn(List.of(prev1, prev2));

        HrSalarySlip curr1 = sampleSlip(9001L, CURR_BATCH_ID, 101L, "2026-06",
                "12000.00", "1500.00", "200.00", "12500.00", "-500.00", null);
        HrSalarySlip curr2 = sampleSlip(9002L, CURR_BATCH_ID, 102L, "2026-06",
                "12000.00", "1500.00", "500.00", "2000.00", "10000.00", null);
        when(salarySlipMapper.selectActiveByBatchId(TENANT_ID, CURR_BATCH_ID)).thenReturn(List.of(curr1, curr2));

        // 仅员工 101 存在启用银行卡，员工 102 缺失
        when(bankCardMapper.selectEmployeeIdsWithActiveCard(eq(TENANT_ID), anyCollection()))
                .thenReturn(List.of(101L));
        when(employeeMapper.selectByIdsOrDepts(eq(TENANT_ID), anyList(), isNull()))
                .thenReturn(List.of(sampleEmployee(101L, "张三", 101L), sampleEmployee(102L, "李四", 102L)));

        PayrollVarianceAuditVO auditVO = service.generateOrRefresh(CURR_BATCH_ID, null, null);

        assertEquals(HrPayrollVarianceAuditService.STATUS_BLOCKED, auditVO.getAuditStatus());
        assertEquals(2, auditVO.getBlockerCount());
        assertEquals(0, auditVO.getWarningCount());
        assertFalse(auditVO.getCanSubmit());
        assertEquals(2, auditVO.getItems().size());
        for (PayrollVarianceItemVO item : auditVO.getItems()) {
            assertEquals(HrPayrollVarianceAuditService.SEVERITY_BLOCKER, item.getSeverity());
            assertEquals(HrPayrollVarianceAuditService.CATEGORY_BLOCKER, item.getChangeCategory());
            assertTrue(item.getBalanced());
            assertEquals(0, item.getAttributionSum().compareTo(item.getNetDelta()));
        }

        // 模拟主表已持久化为 BLOCKED，验证提交强门禁阻断
        HrPayrollVarianceAudit persisted = new HrPayrollVarianceAudit();
        persisted.setAuditId(auditVO.getAuditId());
        persisted.setTenantId(TENANT_ID);
        persisted.setBatchId(CURR_BATCH_ID);
        persisted.setBlockerCount(2);
        persisted.setWarningCount(0);
        persisted.setConfirmedWarningCount(0);
        persisted.setAuditStatus(HrPayrollVarianceAuditService.STATUS_BLOCKED);
        when(auditMapper.selectByBatchId(TENANT_ID, CURR_BATCH_ID)).thenReturn(persisted);

        HrBusinessException submitBlocked = assertThrows(
                HrBusinessException.class,
                () -> service.assertPassedForSubmit(CURR_BATCH_ID)
        );
        assertEquals("PAYROLL_VARIANCE_AUDIT_NOT_PASSED", submitBlocked.getCode());

        // 红线阻断项禁止人工签注确认跳过
        HrPayrollVarianceItem blockerItem = new HrPayrollVarianceItem();
        blockerItem.setItemId(801L);
        blockerItem.setAuditId(persisted.getAuditId());
        blockerItem.setBatchId(CURR_BATCH_ID);
        blockerItem.setEmployeeId(101L);
        blockerItem.setSeverity(HrPayrollVarianceAuditService.SEVERITY_BLOCKER);
        when(itemMapper.selectByBatchAndItemId(TENANT_ID, CURR_BATCH_ID, 801L)).thenReturn(blockerItem);

        HrBusinessException confirmBlocked = assertThrows(
                HrBusinessException.class,
                () -> service.confirmItem(CURR_BATCH_ID, 801L, "试图跳过红线")
        );
        assertEquals("BLOCKER_CANNOT_CONFIRM", confirmBlocked.getCode());
    }

    @Test
    void netSurge25PercentNewHireAndOffboardTriggerWarningWithExactConservation() {
        setupBatchAndPeriod();
        HrPayrollBatch baseline = sampleBatch(PREV_BATCH_ID, "PAY-2026-05", "PAID");
        when(auditMapper.selectLatestBaselineBatch(
                eq(TENANT_ID), eq(CURR_BATCH_ID), nullable(LocalDate.class), nullable(LocalDate.class)))
                .thenReturn(baseline);

        // 员工 201：上期实发 16000，本期实发 20000（暴涨 +25.00% -> WARNING / SPIKE）
        // 员工 202：上期无记录，本期新入职实发 9500 -> WARNING / NEW_HIRE
        // 员工 203：上期实发 11000，本期未入批（离职）-> WARNING / OFFBOARD
        // 员工 204：上期实发 10000，本期实发 10200（+2.00% < 15% 且差额 200 < 2000）-> INFO / NORMAL
        when(batchEmployeeMapper.selectByBatchIdOrderEmployeeAsc(TENANT_ID, CURR_BATCH_ID)).thenReturn(List.of(
                sampleBatchEmployee(201L, "王五", "SUCCESS", 9101L),
                sampleBatchEmployee(202L, "赵六", "SUCCESS", 9102L),
                sampleBatchEmployee(204L, "孙七", "SUCCESS", 9104L)
        ));

        List<Map<String, Object>> prev201Comps = List.of(
                component("基本工资", "EARNING", "EMPLOYEE_COMPENSATION", null, "20000.00"),
                component("社保公积金（个人）", "DEDUCTION", null, null, "3000.00"),
                component("个人所得税", "DEDUCTION", null, null, "1000.00")
        );
        List<Map<String, Object>> curr201Comps = List.of(
                component("基本工资", "EARNING", "EMPLOYEE_COMPENSATION", null, "22000.00"),
                component("加班费", "EARNING", "COMPENSATION_CHANGE", "HR_OVERTIME", "3800.00"),
                component("社保公积金（个人）", "DEDUCTION", null, null, "3200.00"),
                component("个人所得税", "DEDUCTION", null, null, "1600.00"),
                component("考勤扣款", "DEDUCTION", null, null, "200.00"),
                component("借款扣还 ADV001", "DEDUCTION", null, "HR_ADVANCE", "800.00")
        );

        HrSalarySlip prev201 = sampleSlip(8101L, PREV_BATCH_ID, 201L, "2026-05",
                "20000.00", "3000.00", "1000.00", "4000.00", "16000.00", prev201Comps);
        HrSalarySlip prev203 = sampleSlip(8103L, PREV_BATCH_ID, 203L, "2026-05",
                "13000.00", "1500.00", "500.00", "2000.00", "11000.00", null);
        HrSalarySlip prev204 = sampleSlip(8104L, PREV_BATCH_ID, 204L, "2026-05",
                "12000.00", "1500.00", "500.00", "2000.00", "10000.00", null);
        when(salarySlipMapper.selectActiveByBatchId(TENANT_ID, PREV_BATCH_ID))
                .thenReturn(List.of(prev201, prev203, prev204));

        // 22000 + 3800 = 25800 gross; 3200 + 1600 + 200 + 800 = 5800 deduction; net = 20000 (+4000 = +25%)
        HrSalarySlip curr201 = sampleSlip(9101L, CURR_BATCH_ID, 201L, "2026-06",
                "25800.00", "3200.00", "1600.00", "5800.00", "20000.00", curr201Comps);
        HrSalarySlip curr202 = sampleSlip(9102L, CURR_BATCH_ID, 202L, "2026-06",
                "11000.00", "1200.00", "300.00", "1500.00", "9500.00", null);
        HrSalarySlip curr204 = sampleSlip(9104L, CURR_BATCH_ID, 204L, "2026-06",
                "12250.00", "1500.00", "550.00", "2050.00", "10200.00", null);
        when(salarySlipMapper.selectActiveByBatchId(TENANT_ID, CURR_BATCH_ID))
                .thenReturn(List.of(curr201, curr202, curr204));

        when(bankCardMapper.selectEmployeeIdsWithActiveCard(eq(TENANT_ID), anyCollection()))
                .thenReturn(List.of(201L, 202L, 204L));
        when(employeeMapper.selectByIdsOrDepts(eq(TENANT_ID), anyList(), isNull())).thenReturn(List.of(
                sampleEmployee(201L, "王五", 101L),
                sampleEmployee(202L, "赵六", 101L),
                sampleEmployee(203L, "周八", 102L),
                sampleEmployee(204L, "孙七", 102L)
        ));

        PayrollVarianceAuditVO auditVO = service.generateOrRefresh(CURR_BATCH_ID, null, null);

        assertEquals(HrPayrollVarianceAuditService.STATUS_PENDING_CONFIRM, auditVO.getAuditStatus());
        assertEquals(0, auditVO.getBlockerCount());
        assertEquals(3, auditVO.getWarningCount());
        assertEquals(0, auditVO.getConfirmedWarningCount());
        assertEquals(1, auditVO.getInfoCount());
        assertFalse(auditVO.getCanSubmit());

        Map<Long, PayrollVarianceItemVO> byEmp = new LinkedHashMap<>();
        for (PayrollVarianceItemVO item : auditVO.getItems()) {
            byEmp.put(item.getEmployeeId(), item);
            assertTrue(item.getBalanced());
            BigDecimal sum = PayrollAttributionCalculator.sumNetImpacts(item.getAttributions());
            assertEquals(0, sum.compareTo(item.getNetDelta()),
                    "归因分项净影响之和必须 100% 严格等于 netDelta，误差 0.00");
        }

        PayrollVarianceItemVO spikeItem = byEmp.get(201L);
        assertNotNull(spikeItem);
        assertEquals(HrPayrollVarianceAuditService.SEVERITY_WARNING, spikeItem.getSeverity());
        assertEquals(HrPayrollVarianceAuditService.CATEGORY_SPIKE, spikeItem.getChangeCategory());
        assertEquals(0, new BigDecimal("4000.00").compareTo(spikeItem.getNetDelta()));
        assertEquals(0, new BigDecimal("25.00").compareTo(spikeItem.getNetDeltaPct()));
        assertEquals("研发部", spikeItem.getDeptName());
        assertTrue(spikeItem.getAttributions().size() >= 6);

        PayrollVarianceItemVO newHireItem = byEmp.get(202L);
        assertEquals(HrPayrollVarianceAuditService.SEVERITY_WARNING, newHireItem.getSeverity());
        assertEquals(HrPayrollVarianceAuditService.CATEGORY_NEW_HIRE, newHireItem.getChangeCategory());

        PayrollVarianceItemVO offboardItem = byEmp.get(203L);
        assertEquals(HrPayrollVarianceAuditService.SEVERITY_WARNING, offboardItem.getSeverity());
        assertEquals(HrPayrollVarianceAuditService.CATEGORY_OFFBOARD, offboardItem.getChangeCategory());
        assertEquals(0, new BigDecimal("-11000.00").compareTo(offboardItem.getNetDelta()));

        PayrollVarianceItemVO normalItem = byEmp.get(204L);
        assertEquals(HrPayrollVarianceAuditService.SEVERITY_INFO, normalItem.getSeverity());
        assertEquals(HrPayrollVarianceAuditService.CATEGORY_NORMAL, normalItem.getChangeCategory());
    }

    @Test
    void attributionCalculatorConservesNetDeltaEvenWithRoundingTailBalance() {
        // 构造存在 0.03 元历史四舍五入尾差的工资单，验证尾差平衡项自动兜底保证误差严格为 0.00
        HrSalarySlip prev = sampleSlip(1L, PREV_BATCH_ID, 301L, "2026-05",
                "15000.00", "2000.00", "600.00", "2600.00", "12400.00", null);
        HrSalarySlip curr = sampleSlip(2L, CURR_BATCH_ID, 301L, "2026-06",
                "18500.00", "2100.00", "950.00", "3050.00", "15450.03", null);

        List<PayrollAttributionLineVO> lines = PayrollAttributionCalculator.buildAttributions(prev, curr);
        BigDecimal expectedNetDelta = new BigDecimal("3050.03");
        BigDecimal actualSum = PayrollAttributionCalculator.sumNetImpacts(lines);

        assertEquals(0, expectedNetDelta.compareTo(actualSum));
        assertTrue(lines.stream().anyMatch(line -> "BALANCE_TAIL".equals(line.getItemKey())
                && new BigDecimal("0.03").compareTo(line.getNetImpact()) == 0));
    }

    @Test
    void confirmWarningTransitionsPendingConfirmToPassedAndUnlocksSubmit() {
        setupBatchAndPeriod();
        when(batchEmployeeMapper.selectByBatchIdOrderEmployeeAsc(TENANT_ID, CURR_BATCH_ID))
                .thenReturn(List.of(sampleBatchEmployee(401L, "陈九", "SUCCESS", 9401L)));

        HrPayrollVarianceAudit audit = new HrPayrollVarianceAudit();
        audit.setAuditId(601L);
        audit.setTenantId(TENANT_ID);
        audit.setBatchId(CURR_BATCH_ID);
        audit.setBaselineBatchId(PREV_BATCH_ID);
        audit.setWarnPctThreshold(new BigDecimal("15.00"));
        audit.setWarnAbsThreshold(new BigDecimal("2000.00"));
        audit.setBlockerCount(0);
        audit.setWarningCount(1);
        audit.setConfirmedWarningCount(0);
        audit.setInfoCount(0);
        audit.setPrevTotalGross(new BigDecimal("16000.00"));
        audit.setCurrTotalGross(new BigDecimal("20000.00"));
        audit.setTotalGrossDelta(new BigDecimal("4000.00"));
        audit.setPrevTotalNet(new BigDecimal("13000.00"));
        audit.setCurrTotalNet(new BigDecimal("16250.00"));
        audit.setTotalNetDelta(new BigDecimal("3250.00"));
        audit.setAuditStatus(HrPayrollVarianceAuditService.STATUS_PENDING_CONFIRM);
        audit.setAuditedTime(LocalDateTime.now());

        HrPayrollVarianceItem warnItem = new HrPayrollVarianceItem();
        warnItem.setItemId(901L);
        warnItem.setTenantId(TENANT_ID);
        warnItem.setAuditId(601L);
        warnItem.setBatchId(CURR_BATCH_ID);
        warnItem.setEmployeeId(401L);
        warnItem.setEmployeeName("陈九");
        warnItem.setDeptName("研发部");
        warnItem.setSeverity(HrPayrollVarianceAuditService.SEVERITY_WARNING);
        warnItem.setChangeCategory(HrPayrollVarianceAuditService.CATEGORY_SPIKE);
        warnItem.setPrevGross(new BigDecimal("16000.00"));
        warnItem.setCurrGross(new BigDecimal("20000.00"));
        warnItem.setPrevTax(new BigDecimal("500.00"));
        warnItem.setCurrTax(new BigDecimal("1250.00"));
        warnItem.setPrevNet(new BigDecimal("13000.00"));
        warnItem.setCurrNet(new BigDecimal("16250.00"));
        warnItem.setNetDelta(new BigDecimal("3250.00"));
        warnItem.setNetDeltaPct(new BigDecimal("25.00"));
        warnItem.setConfirmedFlag(0);

        when(auditMapper.selectByBatchId(TENANT_ID, CURR_BATCH_ID)).thenReturn(audit);
        when(itemMapper.selectByBatchAndItemId(TENANT_ID, CURR_BATCH_ID, 901L)).thenReturn(warnItem);
        when(itemMapper.selectByAuditId(TENANT_ID, 601L, null, null)).thenReturn(List.of(warnItem));

        // 确认前：提交必须被强门禁阻断
        HrBusinessException beforeConfirm = assertThrows(
                HrBusinessException.class,
                () -> service.assertPassedForSubmit(CURR_BATCH_ID)
        );
        assertEquals("PAYROLL_VARIANCE_AUDIT_NOT_PASSED", beforeConfirm.getCode());

        // 模拟签注确认入库后，countConfirmedWarnings 返回 1 且主表状态更新为 PASSED
        doAnswer(invocation -> {
            warnItem.setConfirmedFlag(1);
            warnItem.setConfirmRemark(invocation.getArgument(3));
            warnItem.setConfirmedBy(invocation.getArgument(4));
            warnItem.setConfirmedTime(invocation.getArgument(5));
            return 1;
        }).when(itemMapper).confirmItem(
                eq(TENANT_ID), eq(CURR_BATCH_ID), eq(901L),
                anyString(), anyString(), any(LocalDateTime.class), anyString(), any(LocalDateTime.class));
        when(itemMapper.countConfirmedWarnings(TENANT_ID, 601L)).thenReturn(1);
        doAnswer(invocation -> {
            audit.setConfirmedWarningCount(invocation.getArgument(2));
            audit.setAuditStatus(invocation.getArgument(3));
            return 1;
        }).when(auditMapper).updateConfirmProgress(
                eq(TENANT_ID), eq(601L), anyInt(), anyString(), anyString(), any(LocalDateTime.class));

        PayrollVarianceAuditVO afterConfirm = service.confirmItem(CURR_BATCH_ID, 901L, "已核对季度调薪单与加班审批单，金额无误");

        assertEquals(HrPayrollVarianceAuditService.STATUS_PASSED, afterConfirm.getAuditStatus());
        assertEquals(1, afterConfirm.getConfirmedWarningCount());
        assertEquals(0, afterConfirm.getUnconfirmedWarningCount());
        assertTrue(afterConfirm.getCanSubmit());
        assertTrue(afterConfirm.getItems().get(0).getConfirmed());
        assertEquals("已核对季度调薪单与加班审批单，金额无误", afterConfirm.getItems().get(0).getConfirmRemark());

        // 确认后：提交门禁自动解锁通过
        assertDoesNotThrow(() -> service.assertPassedForSubmit(CURR_BATCH_ID));
    }

    @Test
    void customThresholdRelaxesWarningIntoInfoAndPassesImmediately() {
        setupBatchAndPeriod();
        HrPayrollBatch baseline = sampleBatch(PREV_BATCH_ID, "PAY-2026-05", "PAID");
        when(auditMapper.selectLatestBaselineBatch(
                eq(TENANT_ID), eq(CURR_BATCH_ID), nullable(LocalDate.class), nullable(LocalDate.class)))
                .thenReturn(baseline);
        when(batchEmployeeMapper.selectByBatchIdOrderEmployeeAsc(TENANT_ID, CURR_BATCH_ID))
                .thenReturn(List.of(sampleBatchEmployee(501L, "林十", "SUCCESS", 9501L)));

        HrSalarySlip prev = sampleSlip(8501L, PREV_BATCH_ID, 501L, "2026-05",
                "12000.00", "1500.00", "500.00", "2000.00", "10000.00", null);
        HrSalarySlip curr = sampleSlip(9501L, CURR_BATCH_ID, 501L, "2026-06",
                "14200.00", "1500.00", "700.00", "2200.00", "12000.00", null);
        when(salarySlipMapper.selectActiveByBatchId(TENANT_ID, PREV_BATCH_ID)).thenReturn(List.of(prev));
        when(salarySlipMapper.selectActiveByBatchId(TENANT_ID, CURR_BATCH_ID)).thenReturn(List.of(curr));
        when(bankCardMapper.selectEmployeeIdsWithActiveCard(eq(TENANT_ID), anyCollection()))
                .thenReturn(List.of(501L));
        when(employeeMapper.selectByIdsOrDepts(eq(TENANT_ID), anyList(), isNull()))
                .thenReturn(List.of(sampleEmployee(501L, "林十", 101L)));

        // 传入放宽阈值（30% / 5000 元），+20% / +2000 元应判定为 INFO，直接 PASSED
        PayrollVarianceAuditVO relaxed = service.generateOrRefresh(
                CURR_BATCH_ID, new BigDecimal("30.00"), new BigDecimal("5000.00"));

        assertEquals(HrPayrollVarianceAuditService.STATUS_PASSED, relaxed.getAuditStatus());
        assertEquals(0, relaxed.getBlockerCount());
        assertEquals(0, relaxed.getWarningCount());
        assertEquals(1, relaxed.getInfoCount());
        assertTrue(relaxed.getCanSubmit());
    }

    private void setupBatchAndPeriod() {
        HrPayrollBatch current = sampleBatch(CURR_BATCH_ID, "PAY-2026-06", "CALCULATED");
        when(batchMapper.selectById(CURR_BATCH_ID)).thenReturn(current);

        HrPayrollPeriod period = new HrPayrollPeriod();
        period.setPeriodId(CURR_PERIOD_ID);
        period.setTenantId(TENANT_ID);
        period.setPeriodName("2026-06");
        period.setStartDate(LocalDate.of(2026, 6, 1));
        period.setEndDate(LocalDate.of(2026, 6, 30));
        period.setStatus("OPEN");
        period.setDeleted(0);
        when(periodMapper.selectById(CURR_PERIOD_ID)).thenReturn(period);
    }

    private HrPayrollBatch sampleBatch(Long batchId, String batchNo, String status) {
        HrPayrollBatch batch = new HrPayrollBatch();
        batch.setBatchId(batchId);
        batch.setTenantId(TENANT_ID);
        batch.setBatchNo(batchNo);
        batch.setPayrollPeriodId(CURR_PERIOD_ID);
        batch.setPostingDate(LocalDate.of(2026, 6, 30));
        batch.setStatus(status);
        batch.setDeleted(0);
        batch.setCreateBy("zhao_hr");
        return batch;
    }

    private HrPayrollBatchEmployee sampleBatchEmployee(Long employeeId,
                                                       String employeeName,
                                                       String calcStatus,
                                                       Long slipId) {
        HrPayrollBatchEmployee row = new HrPayrollBatchEmployee();
        row.setBatchEmployeeId(employeeId * 10);
        row.setTenantId(TENANT_ID);
        row.setBatchId(CURR_BATCH_ID);
        row.setEmployeeId(employeeId);
        row.setEmployeeName(employeeName);
        row.setCalcStatus(calcStatus);
        row.setSalarySlipId(slipId);
        return row;
    }

    private HrEmployee sampleEmployee(Long id, String name, Long deptId) {
        HrEmployee employee = new HrEmployee();
        employee.setId(id);
        employee.setTenantId(TENANT_ID);
        employee.setName(name);
        employee.setDeptId(deptId);
        employee.setDeleted(0);
        return employee;
    }

    private HrSalarySlip sampleSlip(Long id,
                                    Long batchId,
                                    Long employeeId,
                                    String periodMonth,
                                    String gross,
                                    String benefit,
                                    String tax,
                                    String deduction,
                                    String net,
                                    List<Map<String, Object>> components) {
        HrSalarySlip slip = new HrSalarySlip();
        slip.setId(id);
        slip.setTenantId(TENANT_ID);
        slip.setBatchId(batchId);
        slip.setEmployeeId(employeeId);
        slip.setPeriodMonth(periodMonth);
        slip.setGrossTotal(new BigDecimal(gross));
        slip.setBenefitAmount(new BigDecimal(benefit));
        slip.setTaxAmount(new BigDecimal(tax));
        slip.setCurrentTax(new BigDecimal(tax));
        slip.setDeductionTotal(new BigDecimal(deduction));
        slip.setNetTotal(new BigDecimal(net));
        slip.setComponents(components);
        slip.setStatus("DRAFT");
        slip.setDeleted(0);
        return slip;
    }

    private Map<String, Object> component(String name,
                                          String type,
                                          String sourceType,
                                          String sourceBizType,
                                          String amount) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("type", type);
        if (sourceType != null) {
            map.put("sourceType", sourceType);
        }
        if (sourceBizType != null) {
            map.put("sourceBizType", sourceBizType);
        }
        map.put("amount", new BigDecimal(amount));
        return map;
    }
}
