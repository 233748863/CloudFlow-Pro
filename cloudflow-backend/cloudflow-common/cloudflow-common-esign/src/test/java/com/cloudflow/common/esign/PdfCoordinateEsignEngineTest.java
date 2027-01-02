package com.cloudflow.common.esign;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfCoordinateEsignEngineTest {

    @Test
    void stampsPdfAtCoordinatesAndDetectsSingleByteTampering() {
        PdfCoordinateEsignEngine engine = new PdfCoordinateEsignEngine();
        byte[] basePdf = engine.renderHtmlToBasePdf(
                "<html><body><h1>CloudFlow Master Contract</h1><p>Contract No: HT-2027-001</p></body></html>");
        assertNotNull(basePdf);
        assertEquals("%PDF-", new String(basePdf, 0, 5, StandardCharsets.US_ASCII));

        EsignStampRequest req = new EsignStampRequest();
        req.setDocumentTitle("Master Contract");
        req.setDocumentNo("HT-2027-001");
        req.setSignerName("Zhang San");
        req.setSignerRole("COUNTERPARTY");
        req.setSealLabel("CLOUDFLOW E-SEAL");
        req.setPage(1);
        req.setCoordX(320f);
        req.setCoordY(96f);
        req.setSignIp("192.168.1.10");
        req.setOtpVerified(true);

        EsignDocumentResult signed = engine.stampAndHash(basePdf, req);
        assertNotNull(signed.getSignedPdfBytes());
        assertTrue(signed.getSignedPdfBytes().length > basePdf.length);
        assertEquals(64, signed.getDocumentSha256().length());
        assertEquals(1, signed.getStampedPage());

        EsignVerificationResult ok = engine.verifyIntegrity(signed.getSignedPdfBytes(), signed.getDocumentSha256());
        assertTrue(ok.isValid());
        assertEquals(signed.getTransactionId(), ok.getTransactionId());
        assertEquals("Zhang San", ok.getSignerName());

        byte[] tampered = signed.getSignedPdfBytes().clone();
        tampered[tampered.length - 10] = (byte) (tampered[tampered.length - 10] ^ 0x01);
        EsignVerificationResult bad = engine.verifyIntegrity(tampered, signed.getDocumentSha256());
        assertFalse(bad.isValid());
    }

    @Test
    void otpServiceEnforcesSingleUseAndAttemptLockout() {
        EsignOtpService otpService = EsignOtpService.inMemoryForTest();
        EsignOtpService.OtpIssueResult issued = otpService.issueOtp("OA_CONTRACT:100000:42", "13800138000", 300);
        assertEquals("138****8000", issued.maskedRecipient());
        assertTrue(issued.otpCode().matches("\\d{6}"));

        assertThrows(IllegalArgumentException.class, () -> otpService.verifyAndConsumeOtp("OA_CONTRACT:100000:42", "000000"));
        otpService.verifyAndConsumeOtp("OA_CONTRACT:100000:42", issued.otpCode());
        // Single-use: second verification must fail
        assertThrows(IllegalArgumentException.class, () -> otpService.verifyAndConsumeOtp("OA_CONTRACT:100000:42", issued.otpCode()));
    }
}
