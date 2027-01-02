package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.esign.EsignOtpService;
import com.cloudflow.common.esign.EsignVerificationResult;
import com.cloudflow.common.esign.PdfCoordinateEsignEngine;
import com.cloudflow.oa.domain.OaContract;
import com.cloudflow.oa.domain.OaContractFulfilmentTerm;
import com.cloudflow.oa.mapper.OaContractFulfilmentTermMapper;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.service.IOaTraceEventService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OaPhase2EsignTest {

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void oaContractEsignFullCycleOtpStampVerifyAndTamperDetection() {
        UserContext.setTenantId(100000L);
        UserContext.setUserId(10L);
        UserContext.setUserName("contract-owner");

        OaContractMapper contractMapper = mock(OaContractMapper.class);
        OaContractFulfilmentTermMapper termMapper = mock(OaContractFulfilmentTermMapper.class);
        OaPrivateFileStorageService fileStorage = mock(OaPrivateFileStorageService.class);
        OaContractPerformanceService performance = mock(OaContractPerformanceService.class);
        IOaTraceEventService trace = mock(IOaTraceEventService.class);
        PdfCoordinateEsignEngine engine = new PdfCoordinateEsignEngine();
        EsignOtpService otpService = spy(EsignOtpService.inMemoryForTest());

        OaContract contract = new OaContract();
        contract.setContractId(301L);
        contract.setTenantId(100000L);
        contract.setContractNo("HT-2027-0301");
        contract.setContractName("CloudFlow Enterprise License Agreement");
        contract.setCounterpartyName("StarTech Corp");
        contract.setAmount(new BigDecimal("180000.00"));
        contract.setCurrency("CNY");
        contract.setStartDate(LocalDate.of(2027, 1, 1));
        contract.setEndDate(LocalDate.of(2027, 12, 31));
        contract.setOwnerId(10L);
        contract.setStatus("APPROVED");
        contract.setSignedFlag(0);
        contract.setDeleted(0);

        OaContractFulfilmentTerm term = new OaContractFulfilmentTerm();
        term.setTermNo(1);
        term.setTermCategory("DELIVERY");
        term.setRequirement("Deploy production cluster");
        term.setDeadlineDate(LocalDate.of(2027, 2, 1));

        when(contractMapper.selectForUpdate(301L, 100000L)).thenReturn(contract);
        when(contractMapper.selectById(301L)).thenReturn(contract);
        when(contractMapper.updateById(any(OaContract.class))).thenReturn(1);
        when(termMapper.selectActiveByContractId(100000L, 301L)).thenReturn(List.of(term));

        AtomicReference<byte[]> storedPdf = new AtomicReference<>();
        when(fileStorage.storeGeneratedPdf(
                eq(OaPrivateFileStorageService.Kind.CONTRACT_SIGNED), anyString(), any(byte[].class)))
                .thenAnswer(inv -> {
                    byte[] bytes = inv.getArgument(2);
                    storedPdf.set(bytes);
                    return new OaPrivateFileStorageService.UploadedFile(9001L, inv.getArgument(1), "oa-file:CONTRACT_SIGNED:9001");
                });
        when(fileStorage.readBytes(OaPrivateFileStorageService.Kind.CONTRACT_SIGNED, "oa-file:CONTRACT_SIGNED:9001"))
                .thenAnswer(inv -> storedPdf.get());

        AtomicReference<String> capturedOtp = new AtomicReference<>();
        doAnswer(inv -> {
            EsignOtpService.OtpIssueResult issued = (EsignOtpService.OtpIssueResult) inv.callRealMethod();
            capturedOtp.set(issued.otpCode());
            return issued;
        }).when(otpService).issueOtp(anyString(), anyString(), anyInt());

        OaContractEsignService service = new OaContractEsignService(
                contractMapper, termMapper, fileStorage, performance, trace, engine, otpService);

        OaContractEsignService.OtpDispatchVO dispatch = service.sendOtp(301L, "13912345678");
        assertEquals("139****5678", dispatch.maskedContact());
        assertNotNull(capturedOtp.get());

        // 错误验证码被拦截
        OaContractEsignService.ContractEsignRequest wrongReq = new OaContractEsignService.ContractEsignRequest(
                "Li Si", "000000", "STARTECH SEAL", 1, 340f, 80f, "Shanghai", "Test");
        assertThrows(IllegalArgumentException.class, () -> service.executeEsign(301L, wrongReq, null));

        // 正确验证码完成坐标盖章与存证
        OaContractEsignService.ContractEsignRequest validReq = new OaContractEsignService.ContractEsignRequest(
                "Li Si", capturedOtp.get(), "STARTECH SEAL", 1, 340f, 80f, "Shanghai", "Formal Sign");
        OaContractEsignService.ContractEsignSummaryVO summary = service.executeEsign(301L, validReq, null);
        assertEquals(301L, summary.contractId());
        assertEquals(64, summary.esignDocHash().length());
        assertEquals("oa-file:CONTRACT_SIGNED:9001", summary.signedFileUrl());
        assertEquals(1, contract.getSignedFlag());
        assertEquals(summary.esignDocHash(), contract.getEsignDocHash());
        verify(performance).synchronize(301L);

        // 原件防篡改验真通过
        EsignVerificationResult ok = service.verifyEsign(301L);
        assertTrue(ok.isValid());
        assertEquals(summary.esignTransactionId(), ok.getTransactionId());

        // 篡改 1 字节后防篡改验真立即失败
        byte[] tampered = storedPdf.get().clone();
        tampered[tampered.length - 8] = (byte) (tampered[tampered.length - 8] ^ 0xFF);
        storedPdf.set(tampered);
        EsignVerificationResult bad = service.verifyEsign(301L);
        assertFalse(bad.isValid());
    }
}
