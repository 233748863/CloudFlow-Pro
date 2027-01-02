package com.cloudflow.hr.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.esign.EsignOtpService;
import com.cloudflow.common.esign.PdfCoordinateEsignEngine;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.domain.entity.HrBankCard;
import com.cloudflow.hr.domain.entity.HrBenefitScheme;
import com.cloudflow.hr.domain.entity.HrContractSignature;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.domain.vo.employee.HrComplianceAlertVO;
import com.cloudflow.hr.mapper.HrBankCardMapper;
import com.cloudflow.hr.mapper.HrContractSignatureMapper;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import com.cloudflow.hr.service.impl.HrContractSignatureServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

class HrPhase2SocialAndComplianceTest {

    @AfterEach
    void cleanup() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void multiCitySocialSecurityClampsFloorAndCapPerInsuranceType() throws Exception {
        // 上海：社保下限 7384，上限 36921；公积金下限 2690，上限 36921
        // 申报基数 50000 超过上限 -> 均按 36921 封顶
        HrSocialSecurityCalculator.CalculationResult shanghaiCap =
                HrSocialSecurityCalculator.calculateForCity("上海", new BigDecimal("50000.00"));
        assertEquals(6, shanghaiCap.items().size());
        assertEquals(new BigDecimal("36921.00"), shanghaiCap.items().get(0).effectiveBase());
        // 个人合计 = 36921 * (8% + 2% + 0.5% + 7%) = 36921 * 0.175 = 6461.18
        assertEquals(new BigDecimal("6461.18"), shanghaiCap.personalTotal());

        // 申报基数 5000 低于上海社保下限 7384（但高于公积金下限 2690）-> 社保按 7384，公积金按 5000
        HrSocialSecurityCalculator.CalculationResult shanghaiFloor =
                HrSocialSecurityCalculator.calculateForCity("上海", new BigDecimal("5000.00"));
        assertEquals(new BigDecimal("7384.00"), shanghaiFloor.items().get(0).effectiveBase());
        assertEquals(new BigDecimal("5000.00"), shanghaiFloor.items().get(5).effectiveBase());

        // 自定义 JSON 分险种方案（含北京医疗 +3 元大病附加）
        HrBenefitScheme customScheme = new HrBenefitScheme();
        customScheme.setCity("北京");
        customScheme.setBenefitConfig(new ObjectMapper().readTree(
                "{\"items\":[{\"code\":\"MEDICAL\",\"name\":\"医疗保险\",\"baseMin\":6821,\"baseMax\":35283,\"personalRate\":0.02,\"companyRate\":0.098,\"personalFixed\":3}]}"));
        HrSocialSecurityCalculator.CalculationResult custom =
                HrSocialSecurityCalculator.calculate(customScheme, new BigDecimal("10000.00"));
        assertEquals(new BigDecimal("203.00"), custom.personalTotal());
        assertEquals(new BigDecimal("980.00"), custom.companyTotal());
    }

    @Test
    void annualBonusSeparateTaxMatchesStatutoryBrackets() {
        // 36,000 / 12 = 3,000 -> 3% 档，速算扣除 0 -> 1,080.00
        HrPayrollTaxCalculator.AnnualBonusTaxResult tier1 =
                HrPayrollTaxCalculator.calculateAnnualBonusTax(new BigDecimal("36000.00"));
        assertEquals(new BigDecimal("0.03"), tier1.applicableRate());
        assertEquals(new BigDecimal("1080.00"), tier1.separateTax());
        assertEquals(new BigDecimal("34920.00"), tier1.netBonus());

        // 144,000 / 12 = 12,000 -> 10% 档，速算扣除 210 -> 14,190.00
        HrPayrollTaxCalculator.AnnualBonusTaxResult tier2 =
                HrPayrollTaxCalculator.calculateAnnualBonusTax(new BigDecimal("144000.00"));
        assertEquals(new BigDecimal("0.10"), tier2.applicableRate());
        assertEquals(new BigDecimal("14190.00"), tier2.separateTax());
    }

    @Test
    void payrollExportProducesValidBankTransferAndTaxDeclarationCsv() {
        TenantContext.setTenantId(100000L);

        HrPayrollBatchMapper batchMapper = mock(HrPayrollBatchMapper.class);
        HrSalarySlipMapper slipMapper = mock(HrSalarySlipMapper.class);
        HrEmployeeMapper employeeMapper = mock(HrEmployeeMapper.class);
        HrBankCardMapper bankCardMapper = mock(HrBankCardMapper.class);

        HrPayrollBatch batch = new HrPayrollBatch();
        batch.setBatchId(70L);
        batch.setTenantId(100000L);
        batch.setBatchNo("PAY20270102");
        batch.setDeleted(0);
        when(batchMapper.selectById(70L)).thenReturn(batch);

        HrSalarySlip slip = new HrSalarySlip();
        slip.setId(701L);
        slip.setEmployeeId(10L);
        slip.setPeriodMonth("2027-01");
        slip.setGrossTotal(new BigDecimal("20000.00"));
        slip.setBenefitAmount(new BigDecimal("3500.00"));
        slip.setCumulativeTaxableIncome(new BigDecimal("11500.00"));
        slip.setCumulativeTaxPayable(new BigDecimal("345.00"));
        slip.setCurrentTax(new BigDecimal("345.00"));
        slip.setNetTotal(new BigDecimal("16155.00"));
        slip.setComponents(List.of(Map.of(
                "type", "TAX_SNAPSHOT",
                "nonTaxableIncome", new BigDecimal("500.00"),
                "specialDeductions", Map.of("1", new BigDecimal("1500.00")))));
        when(slipMapper.selectActiveByBatchId(100000L, 70L)).thenReturn(List.of(slip));

        HrEmployee emp = new HrEmployee();
        emp.setId(10L);
        emp.setEmployeeNo("EMP001");
        emp.setName("王明");
        when(employeeMapper.selectById(10L)).thenReturn(emp);

        HrBankCard card = new HrBankCard();
        card.setBankName("招商银行");
        card.setBankBranch("上海张江支行");
        card.setAccountNo("6225880100001234");
        card.setAccountHolder("王明");
        card.setIsPrimary(true);
        card.setStatus("ACTIVE");
        when(bankCardMapper.selectByEmployee(100000L, 10L)).thenReturn(List.of(card));

        HrPayrollExportService exportService = new HrPayrollExportService(
                batchMapper, slipMapper, employeeMapper, bankCardMapper);

        String bankCsv = new String(exportService.exportBankTransferCsv(70L), StandardCharsets.UTF_8);
        assertTrue(bankCsv.contains("招商银行"));
        assertTrue(bankCsv.contains("6225880100001234"));
        assertTrue(bankCsv.contains("16155.00"));

        String taxCsv = new String(exportService.exportTaxDeclarationCsv(70L), StandardCharsets.UTF_8);
        assertTrue(taxCsv.contains("EMP001"));
        assertTrue(taxCsv.contains("20000.00"));
        assertTrue(taxCsv.contains("1500.00"));
        assertTrue(taxCsv.contains("345.00"));
    }

    @Test
    void complianceAlertDetectsDoubleWageRiskProbationExpiringAndOpenEndedContract() {
        LocalDate today = LocalDate.of(2027, 1, 2);

        // Case 1: 入职 32 天未签合同 + 试用期剩余 10 天
        HrEmployee newHire = new HrEmployee();
        newHire.setId(1L);
        newHire.setEmployeeNo("EMP101");
        newHire.setName("赵新");
        newHire.setEmployeeStatus("PROBATION");
        newHire.setHireDate(today.minusDays(32));
        newHire.setRegularDate(today.plusDays(10));

        List<HrComplianceAlertVO> alerts1 = new ArrayList<>();
        HrComplianceAlertService.evaluateEmployee(newHire, List.of(), today, alerts1);
        assertTrue(alerts1.stream().anyMatch(a -> "UNSIGNED_CONTRACT_RISK".equals(a.getAlertType()) && "CRITICAL".equals(a.getSeverity())));
        assertTrue(alerts1.stream().anyMatch(a -> "PROBATION_EXPIRING".equals(a.getAlertType())));

        // Case 2: 连续两次固定期限合同且 20 天后到期 -> 合同到期预警 + 无固定期限法定条件预警
        HrEmployee veteran = new HrEmployee();
        veteran.setId(2L);
        veteran.setEmployeeNo("EMP102");
        veteran.setName("钱老");
        veteran.setEmployeeStatus("ACTIVE");
        veteran.setHireDate(today.minusYears(6));

        HrEmployeeContract c1 = new HrEmployeeContract();
        c1.setId(11L);
        c1.setContractType("FIXED_TERM");
        c1.setContractNo("HT-001");
        c1.setStatus("EXPIRED");
        c1.setSignStatus("SIGNED");
        c1.setEndDate(today.minusYears(3));
        c1.setDeleted(0);

        HrEmployeeContract c2 = new HrEmployeeContract();
        c2.setId(12L);
        c2.setContractType("FIXED_TERM");
        c2.setContractNo("HT-002");
        c2.setStatus("ACTIVE");
        c2.setSignStatus("SIGNED");
        c2.setEndDate(today.plusDays(20));
        c2.setDeleted(0);

        List<HrComplianceAlertVO> alerts2 = new ArrayList<>();
        HrComplianceAlertService.evaluateEmployee(veteran, List.of(c1, c2), today, alerts2);
        assertTrue(alerts2.stream().anyMatch(a -> "CONTRACT_EXPIRING".equals(a.getAlertType())));
        assertTrue(alerts2.stream().anyMatch(a -> "OPEN_ENDED_CONTRACT_REQUIRED".equals(a.getAlertType())));
    }

    @Test
    void hrContractSignatureOtpEsignGeneratesStampedPdfAndHash() {
        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(22L);
        UserContext.setUserName("emp22");

        HrContractSignatureMapper signatureMapper = mock(HrContractSignatureMapper.class);
        HrEmployeeContractMapper contractMapper = mock(HrEmployeeContractMapper.class);
        HrEmployeeMapper employeeMapper = mock(HrEmployeeMapper.class);
        HrEssSupport essSupport = mock(HrEssSupport.class);
        WorkflowServiceClient workflowClient = mock(WorkflowServiceClient.class);
        OutboxPublisher outboxPublisher = mock(OutboxPublisher.class);
        RuntimeSysConfigService sysConfigService = mock(RuntimeSysConfigService.class);
        PdfCoordinateEsignEngine engine = new PdfCoordinateEsignEngine();
        EsignOtpService otpService = spy(EsignOtpService.inMemoryForTest());

        HrContractSignature sig = new HrContractSignature();
        sig.setId(501L);
        sig.setTenantId(100000L);
        sig.setContractId(801L);
        sig.setSignerId(22L);
        sig.setSignStatus("PENDING");
        sig.setExpireTime(LocalDateTime.now().plusDays(3));
        sig.setDeleted(0);

        HrEmployeeContract contract = new HrEmployeeContract();
        contract.setId(801L);
        contract.setTenantId(100000L);
        contract.setEmployeeId(22L);
        contract.setContractNo("HR-HT-2027-0801");
        contract.setContractType("FIXED_TERM");
        contract.setStartDate(LocalDate.of(2027, 1, 1));
        contract.setEndDate(LocalDate.of(2030, 1, 1));

        HrEmployee employee = new HrEmployee();
        employee.setId(22L);
        employee.setEmployeeNo("EMP022");
        employee.setName("Chen Ming");
        employee.setPhone("13800138022");

        when(signatureMapper.selectById(501L)).thenReturn(sig);
        when(contractMapper.selectById(801L)).thenReturn(contract);
        when(employeeMapper.selectById(22L)).thenReturn(employee);

        AtomicReference<String> capturedOtp = new AtomicReference<>();
        doAnswer(inv -> {
            EsignOtpService.OtpIssueResult issued = (EsignOtpService.OtpIssueResult) inv.callRealMethod();
            capturedOtp.set(issued.otpCode());
            return issued;
        }).when(otpService).issueOtp(anyString(), anyString(), anyInt());

        HrContractSignatureServiceImpl service = new HrContractSignatureServiceImpl(
                signatureMapper, contractMapper, employeeMapper, essSupport,
                workflowClient, outboxPublisher, new ObjectMapper(), sysConfigService,
                engine, otpService);

        IHrContractSignatureService.HrContractOtpVO otpRes = service.sendSignOtp(501L);
        assertEquals("138****8022", otpRes.maskedContact());
        assertNotNull(capturedOtp.get());

        // 错误验证码被拒
        assertThrows(IllegalArgumentException.class,
                () -> service.completeEsignWithOtp(501L, "999999", 360f, 72f, "10.0.0.5"));

        // 正确验证码签署成功并回写防篡改哈希
        IHrContractSignatureService.HrContractEsignResultVO signed =
                service.completeEsignWithOtp(501L, capturedOtp.get(), 360f, 72f, "10.0.0.5");
        assertTrue(signed.otpVerified());
        String docHash = signed.esignDocHash();
        assertNotNull(docHash);
        assertEquals(64, docHash.length());
        verify(signatureMapper).markEsigned(
                eq(100000L), eq(501L), anyString(), eq(docHash), eq("10.0.0.5"),
                any(LocalDateTime.class), any(LocalDateTime.class));
        verify(contractMapper).updateSignStatus(
                eq(100000L), eq(801L), eq("SIGNED"), any(LocalDateTime.class), any(LocalDateTime.class));

        // 签后渲染 PDF 为合法 PDF 文档
        sig.setSignStatus("SIGNED");
        sig.setOtpVerifiedFlag(1);
        sig.setEsignTransactionId(signed.esignTransactionId());
        sig.setIpAddress("10.0.0.5");
        byte[] pdfBytes = service.renderSignedContractPdf(501L);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));
    }
}
