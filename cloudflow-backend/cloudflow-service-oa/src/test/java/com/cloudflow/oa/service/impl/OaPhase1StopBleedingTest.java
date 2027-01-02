package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BizExpenseItem;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.OaBudgetLedger;
import com.cloudflow.oa.domain.OaBudgetLine;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.dto.BusinessRuleDTO;
import com.cloudflow.oa.domain.vo.PurchaseItemVO;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import com.cloudflow.oa.mapper.BizPaymentRequestMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.mapper.OaBudgetAdjustmentMapper;
import com.cloudflow.oa.mapper.OaBudgetLedgerMapper;
import com.cloudflow.oa.mapper.OaBudgetLineMapper;
import com.cloudflow.oa.mapper.OaBudgetPlanMapper;
import com.cloudflow.oa.mapper.OaBudgetSubjectMapper;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.remote.RemoteBusinessRuleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OaPhase1StopBleedingTest {

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void budgetSubjectAggregatorMergesDuplicateSubjectsAndBlocksPartialMissingSubject() {
        BizExpenseItem item1 = new BizExpenseItem();
        item1.setBudgetSubjectCode("TRAVEL");
        item1.setBudgetSubjectName("差旅费");
        item1.setAmount(new BigDecimal("1200.00"));

        BizExpenseItem item2 = new BizExpenseItem();
        item2.setBudgetSubjectCode("TRAVEL");
        item2.setBudgetSubjectName("差旅费");
        item2.setAmount(new BigDecimal("800.00"));

        BizExpenseItem item3 = new BizExpenseItem();
        item3.setBudgetSubjectCode("MEAL");
        item3.setBudgetSubjectName("业务招待");
        item3.setAmount(new BigDecimal("500.00"));

        List<OaBudgetSubjectAggregator.SubjectBucket> buckets = OaBudgetSubjectAggregator.aggregateExpenseItems(
                List.of(item1, item2, item3), null, null, new BigDecimal("2500.00"));
        assertEquals(2, buckets.size());
        assertEquals("TRAVEL", buckets.get(0).subjectCode());
        assertEquals(new BigDecimal("2000.00"), buckets.get(0).amount());
        assertEquals("MEAL", buckets.get(1).subjectCode());
        assertEquals(new BigDecimal("500.00"), buckets.get(1).amount());

        BizExpenseItem blankLine = new BizExpenseItem();
        blankLine.setAmount(new BigDecimal("300.00"));
        assertThrows(IllegalArgumentException.class, () -> OaBudgetSubjectAggregator.aggregateExpenseItems(
                List.of(item1, blankLine), null, null, new BigDecimal("1500.00")));
    }

    @Test
    void writeoffBudgetAllowOverrunUsesForceWriteoffInsteadOfDeadlocking() {
        OaBudgetSubjectMapper subjectMapper = mock(OaBudgetSubjectMapper.class);
        OaBudgetAdjustmentMapper adjustmentMapper = mock(OaBudgetAdjustmentMapper.class);
        OaBudgetLineMapper lineMapper = mock(OaBudgetLineMapper.class);
        OaBudgetLedgerMapper ledgerMapper = mock(OaBudgetLedgerMapper.class);
        RemoteBusinessRuleService ruleService = mock(RemoteBusinessRuleService.class);
        OaWorkflowBridgeService bridgeService = mock(OaWorkflowBridgeService.class);
        OaBudgetPlanMapper planMapper = mock(OaBudgetPlanMapper.class);

        OaBudgetServiceImpl service = new OaBudgetServiceImpl(
                subjectMapper, adjustmentMapper, lineMapper, ledgerMapper, ruleService, bridgeService);
        setField(service, "baseMapper", planMapper);

        OaBudgetPlan plan = new OaBudgetPlan();
        plan.setBudgetId(10L);
        plan.setTenantId(100000L);
        plan.setTotalAmount(new BigDecimal("1000.00"));
        when(planMapper.selectEffectiveBudget("DEPT", 20L)).thenReturn(plan);
        when(planMapper.selectById(10L)).thenReturn(plan);

        OaBudgetLine line = new OaBudgetLine();
        line.setLineId(101L);
        line.setBudgetId(10L);
        line.setSubjectCode("TRAVEL");
        line.setSubjectName("差旅费");
        line.setAmount(new BigDecimal("1000.00"));
        line.setReservedAmount(BigDecimal.ZERO);
        line.setActualAmount(new BigDecimal("900.00"));
        line.setAvailableAmount(new BigDecimal("100.00"));
        when(lineMapper.selectByBudgetIdAndSubjectCode(10L, "TRAVEL")).thenReturn(line);
        when(lineMapper.forceWriteoffAmount(101L, new BigDecimal("500.00"))).thenReturn(1);

        OaBudgetLine updatedLine = new OaBudgetLine();
        updatedLine.setLineId(101L);
        updatedLine.setAmount(new BigDecimal("1000.00"));
        updatedLine.setReservedAmount(BigDecimal.ZERO);
        updatedLine.setActualAmount(new BigDecimal("1400.00"));
        updatedLine.setAvailableAmount(new BigDecimal("-400.00"));
        when(lineMapper.selectById(101L)).thenReturn(updatedLine);
        when(lineMapper.selectByBudgetId(10L)).thenReturn(List.of(updatedLine));

        when(ledgerMapper.countByUniqueClaim(anyLong(), anyString(), anyLong(), anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(0L);
        when(ledgerMapper.insert(any(OaBudgetLedger.class))).thenAnswer(invocation -> {
            OaBudgetLedger ledger = invocation.getArgument(0);
            ledger.setLedgerId(88L);
            return 1;
        });

        service.writeoffBudgetAllowOverrun(
                OaBusinessTypes.EXPENSE_CLAIM, 55L, "BX202701020001",
                20L, "研发部", null, null,
                "TRAVEL", "差旅费", new BigDecimal("500.00"), "超预算特批核销");

        verify(lineMapper).forceWriteoffAmount(101L, new BigDecimal("500.00"));
        verify(lineMapper, never()).writeoffAmount(anyLong(), any(BigDecimal.class));
        verify(ledgerMapper).updateAvailableAfter(88L, new BigDecimal("-400.00"));
    }

    @Test
    void requireSubjectRuleBlocksMissingSubjectEvenUnderReserveWithFallback() {
        RemoteBusinessRuleService ruleService = mock(RemoteBusinessRuleService.class);
        OaBudgetPlanMapper planMapper = mock(OaBudgetPlanMapper.class);
        OaBudgetServiceImpl service = new OaBudgetServiceImpl(
                mock(OaBudgetSubjectMapper.class),
                mock(OaBudgetAdjustmentMapper.class),
                mock(OaBudgetLineMapper.class),
                mock(OaBudgetLedgerMapper.class),
                ruleService,
                mock(OaWorkflowBridgeService.class));
        setField(service, "baseMapper", planMapper);

        BusinessRuleDTO rule = new BusinessRuleDTO();
        rule.setRuleCode("oa.budget.require.subject");
        rule.setEnabled(1);
        rule.setThresholdValue(BigDecimal.ONE);
        when(ruleService.getEffectiveRule("oa.budget.require.subject")).thenReturn(R.ok(rule));

        OaBudgetPlan plan = new OaBudgetPlan();
        plan.setBudgetId(10L);
        when(planMapper.selectEffectiveBudget("DEPT", 20L)).thenReturn(plan);

        assertThrows(IllegalArgumentException.class, () -> service.reserveBudgetWithFallback(
                OaBusinessTypes.EXPENSE_CLAIM, 56L, "BX202701020002",
                20L, "研发部", null, null,
                null, null, new BigDecimal("300.00"), "空科目提交"));
    }

    @Test
    void purchaseLinkedPaymentWritesOffPurchaseBudgetInsteadOfZombieFreeze() {
        UserContext.setUserName("cashier");
        BizPaymentRequestMapper paymentMapper = mock(BizPaymentRequestMapper.class);
        BizPurchaseRequestMapper purchaseMapper = mock(BizPurchaseRequestMapper.class);
        IOaBudgetService budgetService = mock(IOaBudgetService.class);

        PaymentRequestServiceImpl service = new PaymentRequestServiceImpl();
        setField(service, "baseMapper", paymentMapper);
        setField(service, "purchaseRequestMapper", purchaseMapper);
        setField(service, "oaBudgetService", budgetService);

        BizPaymentRequest payment = new BizPaymentRequest();
        payment.setId(900L);
        payment.setPaymentNo("FK202701020001");
        payment.setStatus("APPROVED");
        payment.setDeleted(0);
        payment.setAmount(new BigDecimal("3000.00"));
        payment.setDeptId(20L);
        payment.setDeptName("行政部");
        payment.setBudgetSubjectCode("OFFICE");
        when(paymentMapper.selectById(900L)).thenReturn(payment);
        when(paymentMapper.updateOrdinaryPayment(any(BizPaymentRequest.class))).thenReturn(1);

        PurchaseRequestVO linkedPurchase = new PurchaseRequestVO();
        linkedPurchase.setId(700L);
        linkedPurchase.setPurchaseNo("CG202701020001");
        linkedPurchase.setDeptId(20L);
        linkedPurchase.setDeptName("行政部");
        linkedPurchase.setProjectId(301L);
        linkedPurchase.setProjectName("办公改造");
        linkedPurchase.setTotalAmount(new BigDecimal("3000.00"));
        PurchaseItemVO pItem1 = new PurchaseItemVO();
        pItem1.setBudgetSubjectCode("OFFICE");
        pItem1.setBudgetSubjectName("办公采购");
        pItem1.setAmount(new BigDecimal("1000.00"));
        PurchaseItemVO pItem2 = new PurchaseItemVO();
        pItem2.setBudgetSubjectCode("OFFICE");
        pItem2.setBudgetSubjectName("办公采购");
        pItem2.setAmount(new BigDecimal("2000.00"));
        linkedPurchase.setItems(List.of(pItem1, pItem2));
        when(purchaseMapper.selectWithItemsByPaymentRequestId(900L)).thenReturn(linkedPurchase);

        boolean paid = service.confirmPaid(900L);
        assertTrue(paid);

        verify(budgetService).writeoffBudget(
                eq(OaBusinessTypes.PURCHASE_REQUEST),
                eq(700L),
                eq("CG202701020001"),
                eq(20L),
                eq("行政部"),
                eq(301L),
                eq("办公改造"),
                eq("OFFICE"),
                eq("办公采购"),
                eq(new BigDecimal("3000.00")),
                anyString());
        verify(budgetService, never()).writeoffBudget(
                eq(OaBusinessTypes.PAYMENT_REQUEST), anyLong(), anyString(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void projectAccountingRecognizesFixedPriceBilledAndContractRevenue() {
        assertEquals(new BigDecimal("100000.00"),
                OaProjectAccountingService.resolveRecognizedRevenue(BigDecimal.ZERO, new BigDecimal("100000.00"), new BigDecimal("120000.00")));
        assertEquals(new BigDecimal("120000.00"),
                OaProjectAccountingService.resolveRecognizedRevenue(BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("120000.00")));
        assertEquals(new BigDecimal("85000.00"),
                OaProjectAccountingService.resolveRecognizedRevenue(new BigDecimal("60000.00"), new BigDecimal("85000.00"), new BigDecimal("100000.00")));
        assertEquals(new BigDecimal("60000.00"),
                OaProjectAccountingService.resolveRecognizedRevenue(new BigDecimal("60000.00"), BigDecimal.ZERO, BigDecimal.ZERO));
    }

    private static void setField(Object target, String fieldName, Object value) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(ex);
            }
        }
        throw new IllegalArgumentException("Field not found: " + fieldName);
    }
}
