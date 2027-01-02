package com.cloudflow.oa.finance;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.finance.domain.FinAccount;
import com.cloudflow.oa.finance.domain.FinApLedger;
import com.cloudflow.oa.finance.domain.FinBankStatement;
import com.cloudflow.oa.finance.domain.FinVoucher;
import com.cloudflow.oa.finance.domain.FinVoucherLine;
import com.cloudflow.oa.finance.mapper.FinAccountingMapper;
import com.cloudflow.oa.finance.service.FinAccountingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OaPhase3FinanceGlTest {

    @AfterEach
    void cleanup() {
        UserContext.clear();
    }

    @Test
    void doubleEntryValidationRejectsUnbalancedAndZeroEntries() {
        // 借贷不等必拒绝
        assertThrows(ServiceException.class, () -> FinAccountingService.validateDoubleEntryLines(List.of(
                new FinAccountingService.VoucherLineInput("660201", "差旅", new BigDecimal("100.00"), BigDecimal.ZERO, null, null, null),
                new FinAccountingService.VoucherLineInput("1002", "银行", BigDecimal.ZERO, new BigDecimal("90.00"), null, null, null)
        )));

        // 单行同时填借贷必拒绝
        assertThrows(ServiceException.class, () -> FinAccountingService.validateDoubleEntryLines(List.of(
                new FinAccountingService.VoucherLineInput("660201", "差旅", new BigDecimal("100.00"), new BigDecimal("100.00"), null, null, null),
                new FinAccountingService.VoucherLineInput("1002", "银行", BigDecimal.ZERO, new BigDecimal("100.00"), null, null, null)
        )));

        // 借贷相等通过
        FinAccountingService.validateDoubleEntryLines(List.of(
                new FinAccountingService.VoucherLineInput("2211", "薪资", new BigDecimal("50000.00"), BigDecimal.ZERO, null, null, null),
                new FinAccountingService.VoucherLineInput("222102", "个税", BigDecimal.ZERO, new BigDecimal("4200.00"), null, null, null),
                new FinAccountingService.VoucherLineInput("1002", "银行实发", BigDecimal.ZERO, new BigDecimal("45800.00"), null, null, null)
        ));
    }

    @Test
    void autoVoucherGeneratesBalancedExpensePaymentPayrollAndRedInkReversal() {
        UserContext.setTenantId(100000L);
        UserContext.setUserName("cfo");

        FinAccountingMapper mapper = mock(FinAccountingMapper.class);
        Map<String, FinAccount> accounts = new HashMap<>();
        for (String[] pair : new String[][]{
                {"1002", "银行存款"}, {"1122", "应收账款"}, {"2202", "应付账款"},
                {"2211", "应付职工薪酬"}, {"222102", "代扣个税"}, {"660201", "管理费用-差旅费"}
        }) {
            FinAccount a = new FinAccount();
            a.setAccountCode(pair[0]);
            a.setAccountName(pair[1]);
            a.setStatus("ACTIVE");
            accounts.put(pair[0], a);
        }
        when(mapper.selectAccounts(eq(100000L), any())).thenReturn(new ArrayList<>(accounts.values()));
        when(mapper.selectAccountByCode(eq(100000L), anyString())).thenAnswer(inv -> accounts.get(inv.getArgument(1)));

        AtomicLong idGen = new AtomicLong(100L);
        Map<Long, FinVoucher> storedVouchers = new HashMap<>();
        Map<Long, List<FinVoucherLine>> storedLines = new HashMap<>();
        when(mapper.insertVoucher(any(FinVoucher.class))).thenAnswer(inv -> {
            FinVoucher v = inv.getArgument(0);
            v.setVoucherId(idGen.incrementAndGet());
            storedVouchers.put(v.getVoucherId(), v);
            return 1;
        });
        when(mapper.insertVoucherLine(any(FinVoucherLine.class))).thenAnswer(inv -> {
            FinVoucherLine l = inv.getArgument(0);
            storedLines.computeIfAbsent(l.getVoucherId(), k -> new ArrayList<>()).add(l);
            return 1;
        });
        when(mapper.selectVoucherById(eq(100000L), anyLong())).thenAnswer(inv -> storedVouchers.get(inv.getArgument(1)));
        when(mapper.selectLinesByVoucherId(eq(100000L), anyLong())).thenAnswer(inv -> storedLines.getOrDefault(inv.getArgument(1), List.of()));

        FinAccountingService service = new FinAccountingService(mapper);

        // 1. 报销打款自动生凭
        BizExpenseClaim claim = new BizExpenseClaim();
        claim.setId(55L);
        claim.setTenantId(100000L);
        claim.setClaimNo("BX202701020001");
        claim.setCategory("TRAVEL");
        claim.setTotalAmount(new BigDecimal("2680.50"));
        FinAccountingService.FinVoucherVO expVoucher = service.generateForExpenseClaim(claim);
        assertEquals("POSTED", expVoucher.status());
        assertEquals(new BigDecimal("2680.50"), expVoucher.totalDebit());
        assertEquals(new BigDecimal("2680.50"), expVoucher.totalCredit());
        assertEquals("660201", expVoucher.lines().get(0).accountCode());
        assertEquals("1002", expVoucher.lines().get(1).accountCode());

        // 2. HR 发薪批次三行自动凭证（应付职工薪酬 = 个税 + 银行实发）
        FinAccountingService.FinVoucherVO payrollVoucher = service.generateFromCrossModule(
                new FinAccountingService.AutoVoucherCommand(
                        100000L, "HR_PAYROLL", 900L, "PAY-202701",
                        LocalDate.of(2027, 1, 31), "全员", null,
                        new BigDecimal("120000.00"), new BigDecimal("8500.00"), "2027年1月发薪"));
        assertEquals(3, payrollVoucher.lines().size());
        assertEquals(new BigDecimal("120000.00"), payrollVoucher.totalDebit());
        assertEquals(new BigDecimal("120000.00"), payrollVoucher.totalCredit());

        // 3. 红字冲销产生负数平衡凭证
        FinAccountingService.FinVoucherVO red = service.reverseVoucher(expVoucher.voucherId(), "金额录错");
        assertEquals(new BigDecimal("-2680.50"), red.totalDebit());
        assertEquals(new BigDecimal("-2680.50"), red.totalCredit());

        // 4. 付款确认自动凭证与应付台账同步
        BizPaymentRequest pay = new BizPaymentRequest();
        pay.setId(77L);
        pay.setTenantId(100000L);
        pay.setPaymentNo("FK202701020007");
        pay.setPayeeName("星辰云供应商");
        pay.setAmount(new BigDecimal("15000.00"));
        FinAccountingService.FinVoucherVO payVoucher = service.generateForPaymentRequest(pay);
        assertEquals("2202", payVoucher.lines().get(0).accountCode());
        assertEquals("1002", payVoucher.lines().get(1).accountCode());
    }

    @Test
    void apAgingBucketsAndBankStatementAutoMatchingWorkAccurately() {
        LocalDate today = LocalDate.of(2027, 1, 2);
        FinApLedger a1 = new FinApLedger();
        a1.setStatus("OPEN");
        a1.setDueDate(today.plusDays(10));
        a1.setUnpaidAmount(new BigDecimal("1000.00"));

        FinApLedger a2 = new FinApLedger();
        a2.setStatus("OPEN");
        a2.setDueDate(today.minusDays(15));
        a2.setUnpaidAmount(new BigDecimal("2000.00"));

        FinApLedger a3 = new FinApLedger();
        a3.setStatus("PARTIAL");
        a3.setDueDate(today.minusDays(45));
        a3.setUnpaidAmount(new BigDecimal("3000.00"));

        FinApLedger a4 = new FinApLedger();
        a4.setStatus("OPEN");
        a4.setDueDate(today.minusDays(120));
        a4.setUnpaidAmount(new BigDecimal("4000.00"));

        FinAccountingService.ApAgingSummaryVO aging = FinAccountingService.computeApAging(List.of(a1, a2, a3, a4), today);
        assertEquals(new BigDecimal("10000.00"), aging.totalUnpaid());
        assertEquals(new BigDecimal("1000.00"), aging.notDue());
        assertEquals(new BigDecimal("2000.00"), aging.days1To30());
        assertEquals(new BigDecimal("3000.00"), aging.days31To60());
        assertEquals(new BigDecimal("4000.00"), aging.over90Days());
        assertEquals(4, aging.openCount());

        // 银行流水按流水号优先匹配，其次按金额+对方户名匹配
        List<FinAccountingMapper.PaymentMatchCandidate> candidates = List.of(
                new FinAccountingMapper.PaymentMatchCandidate(1L, "FK-001", "华为云服务", new BigDecimal("8800.00"), "CMB-20270102-888"),
                new FinAccountingMapper.PaymentMatchCandidate(2L, "FK-002", "阿里云计算", new BigDecimal("3200.00"), null)
        );
        FinBankStatement bySerial = new FinBankStatement();
        bySerial.setSerialNo("CMB-20270102-888");
        bySerial.setAmount(new BigDecimal("8800.00"));
        FinAccountingMapper.PaymentMatchCandidate m1 = FinAccountingService.findMatchingPayment(bySerial, candidates);
        assertNotNull(m1);
        assertEquals("FK-001", m1.paymentNo());

        FinBankStatement byAmountAndName = new FinBankStatement();
        byAmountAndName.setSerialNo("ICBC-999");
        byAmountAndName.setAmount(new BigDecimal("3200.00"));
        byAmountAndName.setCounterpartyName("阿里云计算有限公司");
        FinAccountingMapper.PaymentMatchCandidate m2 = FinAccountingService.findMatchingPayment(byAmountAndName, candidates);
        assertNotNull(m2);
        assertEquals("FK-002", m2.paymentNo());
        assertTrue(m2.amount().compareTo(new BigDecimal("3200.00")) == 0);
    }
}
