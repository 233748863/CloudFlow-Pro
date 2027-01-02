package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.BizPurchaseItem;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.SysSupplier;
import com.cloudflow.oa.domain.dto.BusinessRuleDTO;
import com.cloudflow.oa.domain.dto.PaymentConfirmPaidRequest;
import com.cloudflow.oa.domain.vo.InvoiceVO;
import com.cloudflow.oa.domain.vo.ThreeWayMatchVO;
import com.cloudflow.oa.mapper.BizExpenseClaimMapper;
import com.cloudflow.oa.mapper.BizPaymentRequestMapper;
import com.cloudflow.oa.mapper.BizPurchaseItemMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.mapper.OaInvoiceMapper;
import com.cloudflow.oa.mapper.OaInvoiceWriteoffMapper;
import com.cloudflow.oa.service.IConsumableService;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.IPaymentRequestService;
import com.cloudflow.oa.service.ISupplierService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OaPhase2ProcurementInvoiceTest {

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void nonConsumablePurchaseItemsCreateWithoutConsumableId() {
        UserContext.setTenantId(100000L);
        UserContext.setUserId(1L);
        UserContext.setUserName("buyer");

        BizPurchaseItemMapper itemMapper = mock(BizPurchaseItemMapper.class);
        BizPurchaseRequestMapper purchaseMapper = mock(BizPurchaseRequestMapper.class);
        ISupplierService supplierService = mock(ISupplierService.class);
        IConsumableService consumableService = mock(IConsumableService.class);
        IPaymentRequestService paymentService = mock(IPaymentRequestService.class);
        IOaBudgetService budgetService = mock(IOaBudgetService.class);
        OaWorkflowBridgeService workflowBridge = mock(OaWorkflowBridgeService.class);
        OaSupplierGovernanceService supplierGovernance = mock(OaSupplierGovernanceService.class);
        OaRfqPurchaseSourceService purchaseSource = mock(OaRfqPurchaseSourceService.class);
        ConsumablePurchaseService consumablePurchases = mock(ConsumablePurchaseService.class);
        OaThreeWayMatchService threeWayMatchService = mock(OaThreeWayMatchService.class);

        PurchaseRequestServiceImpl service = new PurchaseRequestServiceImpl(
                itemMapper, supplierService, consumableService, paymentService, budgetService,
                workflowBridge, supplierGovernance, purchaseSource, consumablePurchases, threeWayMatchService);
        setField(service, "baseMapper", purchaseMapper);

        SysSupplier supplier = new SysSupplier();
        supplier.setSupplierId(50L);
        supplier.setSupplierName("华为云服务商");
        supplier.setStatus("ACTIVE");
        supplier.setDeleted(0);
        when(supplierService.getById(50L)).thenReturn(supplier);
        when(purchaseMapper.getTodayMaxSeq()).thenReturn(2);
        when(purchaseMapper.insert(any(BizPurchaseRequest.class))).thenAnswer(invocation -> {
            BizPurchaseRequest req = invocation.getArgument(0);
            req.setId(88L);
            return 1;
        });

        BizPurchaseRequest request = new BizPurchaseRequest();
        request.setSupplierId(50L);
        request.setReason("年度云服务器与测试机采购");

        BizPurchaseItem serviceLine = new BizPurchaseItem();
        serviceLine.setItemType("SERVICE");
        serviceLine.setConsumableName("企业云服务器年度算力包");
        serviceLine.setSpec("32C64G");
        serviceLine.setQuantity(2);
        serviceLine.setUnitPrice(new BigDecimal("12000.00"));

        BizPurchaseItem assetLine = new BizPurchaseItem();
        assetLine.setItemType("ASSET");
        assetLine.setConsumableName("高性能研发工作站");
        assetLine.setUnit("台");
        assetLine.setQuantity(1);
        assetLine.setUnitPrice(new BigDecimal("16000.00"));

        boolean created = service.createPurchase(request, List.of(serviceLine, assetLine));
        assertTrue(created);
        assertEquals(new BigDecimal("40000.00"), request.getTotalAmount());
        assertEquals("CNY", request.getCurrency());
        assertEquals("UNMATCHED", request.getThreeWayMatchStatus());
        assertEquals("项", serviceLine.getUnit());

        BizPurchaseItem badConsumable = new BizPurchaseItem();
        badConsumable.setItemType("CONSUMABLE");
        badConsumable.setConsumableName("打印纸");
        badConsumable.setQuantity(5);
        badConsumable.setUnitPrice(new BigDecimal("30.00"));
        BizPurchaseRequest req2 = new BizPurchaseRequest();
        req2.setSupplierId(50L);
        req2.setReason("缺少耗材ID");
        assertThrows(IllegalArgumentException.class, () -> service.createPurchase(req2, List.of(badConsumable)));
    }

    @Test
    void threeWayMatchEvaluatesMatchedVarianceBlockedAndMissingReceipt() {
        OaThreeWayMatchService matchService = new OaThreeWayMatchService(
                mock(BizPurchaseRequestMapper.class),
                mock(BizPurchaseItemMapper.class),
                mock(OaInvoiceMapper.class),
                mock(OaBusinessRuleService.class));

        BizPurchaseRequest po = new BizPurchaseRequest();
        po.setId(100L);
        po.setPurchaseNo("CG202701020001");
        po.setTotalAmount(new BigDecimal("10000.00"));

        BizPurchaseItem item = new BizPurchaseItem();
        item.setItemType("GOODS");
        item.setQuantity(10);
        item.setReceivedQuantity(10);
        item.setUnitPrice(new BigDecimal("1000.00"));
        item.setAmount(new BigDecimal("10000.00"));

        OaInvoice invMatched = new OaInvoice();
        invMatched.setInvoiceId(1L);
        invMatched.setInvoiceDirection("INPUT");
        invMatched.setStatus("BOUND");
        invMatched.setDeleted(0);
        invMatched.setVerifiedFlag(1);
        invMatched.setGrossAmount(new BigDecimal("10150.00"));

        ThreeWayMatchVO matched = matchService.evaluate(po, List.of(item), List.of(invMatched), new BigDecimal("0.02"), true);
        assertEquals("MATCHED", matched.getMatchStatus());
        assertTrue(matched.getBlockingReasons().isEmpty());

        OaInvoice invOver = new OaInvoice();
        invOver.setInvoiceId(2L);
        invOver.setInvoiceDirection("INPUT");
        invOver.setStatus("BOUND");
        invOver.setDeleted(0);
        invOver.setGrossAmount(new BigDecimal("10500.00"));

        ThreeWayMatchVO blocked = matchService.evaluate(po, List.of(item), List.of(invOver), new BigDecimal("0.02"), false);
        assertEquals("VARIANCE_BLOCKED", blocked.getMatchStatus());
        assertTrue(!blocked.getBlockingReasons().isEmpty());

        item.setReceivedQuantity(0);
        ThreeWayMatchVO missingGrn = matchService.evaluate(po, List.of(item), List.of(invMatched), new BigDecimal("0.02"), true);
        assertEquals("MISSING_RECEIPT", missingGrn.getMatchStatus());
        assertTrue(!missingGrn.getBlockingReasons().isEmpty());
    }

    @Test
    void invoicePriceTaxValidationAndVerificationWorkStrictly() {
        UserContext.setTenantId(100000L);
        UserContext.setUserName("finance");

        OaInvoiceMapper invoiceMapper = mock(OaInvoiceMapper.class);
        OaInvoiceWriteoffMapper writeoffMapper = mock(OaInvoiceWriteoffMapper.class);
        OaInvoiceReceiptService receiptService = mock(OaInvoiceReceiptService.class);
        OaInvoiceServiceImpl service = new OaInvoiceServiceImpl(
                writeoffMapper,
                mock(BizExpenseClaimMapper.class),
                mock(BizPaymentRequestMapper.class),
                mock(OaContractMapper.class),
                receiptService,
                mock(OutboxPublisher.class),
                new ObjectMapper(),
                mock(OaProjectAccountingService.class));
        setField(service, "baseMapper", invoiceMapper);

        when(invoiceMapper.countActiveByCodeAndNo(eq(100000L), eq("031002300111"), eq("12345678"), isNull())).thenReturn(0L);
        when(invoiceMapper.insert(any(OaInvoice.class))).thenReturn(1);

        OaInvoice validInv = new OaInvoice();
        validInv.setInvoiceDirection("INPUT");
        validInv.setInvoiceCode("031002300111");
        validInv.setInvoiceNo("12345678");
        validInv.setGrossAmount(new BigDecimal("11300.00"));
        validInv.setTaxAmount(new BigDecimal("1300.00"));
        assertTrue(service.createInvoice(validInv));
        assertEquals(new BigDecimal("10000.00"), validInv.getNetAmount());
        assertEquals(new BigDecimal("0.1300"), validInv.getTaxRate());
        assertEquals(0, validInv.getVerifiedFlag());
        assertEquals(0L, validInv.getDeleteToken());

        OaInvoice mismatchedInv = new OaInvoice();
        mismatchedInv.setInvoiceDirection("INPUT");
        mismatchedInv.setInvoiceCode("031002300111");
        mismatchedInv.setInvoiceNo("87654321");
        mismatchedInv.setGrossAmount(new BigDecimal("11300.00"));
        mismatchedInv.setNetAmount(new BigDecimal("9000.00"));
        mismatchedInv.setTaxAmount(new BigDecimal("1300.00"));
        assertThrows(IllegalArgumentException.class, () -> service.createInvoice(mismatchedInv));

        OaInvoice persisted = new OaInvoice();
        persisted.setInvoiceId(500L);
        persisted.setTenantId(100000L);
        persisted.setInvoiceDirection("INPUT");
        persisted.setInvoiceCode("031002300111");
        persisted.setInvoiceNo("12345678");
        persisted.setGrossAmount(new BigDecimal("11300.00"));
        persisted.setNetAmount(new BigDecimal("10000.00"));
        persisted.setTaxAmount(new BigDecimal("1300.00"));
        persisted.setStatus("BOUND");
        persisted.setDeleted(0);
        persisted.setVersion(1);
        when(invoiceMapper.selectById(500L)).thenReturn(persisted);
        when(invoiceMapper.lockById(500L, 100000L)).thenReturn(persisted);
        when(invoiceMapper.countActiveByCodeAndNo(100000L, "031002300111", "12345678", 500L)).thenReturn(0L);
        when(invoiceMapper.updateById(any(OaInvoice.class))).thenReturn(1);
        when(writeoffMapper.selectByInvoiceId(500L)).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class, () -> service.verifyInvoice(500L, null));
        InvoiceVO verified = service.verifyInvoice(500L, "654321");
        assertEquals(1, verified.getVerifiedFlag());
        assertEquals("654321", verified.getVerifyCode());
        assertNotNull(verified.getVerifyTime());
    }

    @Test
    void paymentConfirmPaidEnforcesInvoiceControlAndSavesBankVoucher() {
        UserContext.setUserName("cashier");

        BizPaymentRequestMapper paymentMapper = mock(BizPaymentRequestMapper.class);
        BizPurchaseRequestMapper purchaseMapper = mock(BizPurchaseRequestMapper.class);
        IOaBudgetService budgetService = mock(IOaBudgetService.class);
        OaInvoiceMapper invoiceMapper = mock(OaInvoiceMapper.class);
        OaBusinessRuleService ruleService = mock(OaBusinessRuleService.class);

        PaymentRequestServiceImpl service = new PaymentRequestServiceImpl();
        setField(service, "baseMapper", paymentMapper);
        setField(service, "purchaseRequestMapper", purchaseMapper);
        setField(service, "oaBudgetService", budgetService);
        setField(service, "oaInvoiceMapper", invoiceMapper);
        setField(service, "oaBusinessRuleService", ruleService);

        BizPaymentRequest payment = new BizPaymentRequest();
        payment.setId(901L);
        payment.setPaymentNo("FK202701020009");
        payment.setStatus("APPROVED");
        payment.setDeleted(0);
        payment.setAmount(new BigDecimal("5000.00"));
        when(paymentMapper.selectById(901L)).thenReturn(payment);
        when(paymentMapper.updateOrdinaryPayment(any(BizPaymentRequest.class))).thenReturn(1);

        BusinessRuleDTO requireRule = new BusinessRuleDTO();
        requireRule.setRuleCode("oa.payment.require.invoice");
        requireRule.setEnabled(1);
        requireRule.setEffect("BLOCK");
        when(ruleService.findEffectiveOptional("oa.payment.require.invoice")).thenReturn(requireRule);

        when(invoiceMapper.selectByPaymentRequestId(901L)).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class, () -> service.confirmPaid(901L, new PaymentConfirmPaidRequest()));

        OaInvoice validInvoice = new OaInvoice();
        validInvoice.setInvoiceId(88L);
        validInvoice.setInvoiceDirection("INPUT");
        validInvoice.setStatus("BOUND");
        validInvoice.setDeleted(0);
        validInvoice.setGrossAmount(new BigDecimal("5000.00"));
        when(invoiceMapper.selectByPaymentRequestId(901L)).thenReturn(List.of(validInvoice));

        PaymentConfirmPaidRequest confirmRequest = new PaymentConfirmPaidRequest();
        confirmRequest.setBankSerialNo("CMB2027010200001888");
        confirmRequest.setReceiptVoucherUrl("/api/system/file/download/voucher-901.pdf");

        assertTrue(service.confirmPaid(901L, confirmRequest));
        ArgumentCaptor<BizPaymentRequest> captor = ArgumentCaptor.forClass(BizPaymentRequest.class);
        verify(paymentMapper).updateOrdinaryPayment(captor.capture());
        assertEquals("CMB2027010200001888", captor.getValue().getBankSerialNo());
        assertEquals("/api/system/file/download/voucher-901.pdf", captor.getValue().getReceiptVoucherUrl());
        assertNotNull(captor.getValue().getPaidTime());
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
