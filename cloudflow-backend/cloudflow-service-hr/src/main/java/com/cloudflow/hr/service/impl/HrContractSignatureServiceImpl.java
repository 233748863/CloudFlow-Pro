package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.esign.EsignDocumentResult;
import com.cloudflow.common.esign.EsignOtpService;
import com.cloudflow.common.esign.EsignStampRequest;
import com.cloudflow.common.esign.PdfCoordinateEsignEngine;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.HrContractSignaturePayload;
import com.cloudflow.hr.domain.entity.HrContractSignature;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.event.HrContractSignatureSubmittedEvent;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrContractSignatureMapper;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.IHrContractSignatureService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrContractSignatureServiceImpl implements IHrContractSignatureService {

    private static final Set<String> CANCELABLE_STATUS = Set.of("PENDING", "APPROVING");
    private static final Set<String> REQUESTABLE_SIGN_STATUS = Set.of("UNSIGNED", "REJECTED", "EXPIRED", "CANCELLED");
    private static final Set<String> CLOSED_CONTRACT_STATUS = Set.of("EXPIRED", "TERMINATED");

    private final HrContractSignatureMapper contractSignatureMapper;
    private final HrEmployeeContractMapper employeeContractMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrEssSupport essSupport;
    private final WorkflowServiceClient workflowServiceClient;
    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final PdfCoordinateEsignEngine esignEngine;
    private final EsignOtpService esignOtpService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cloudflow.common.redis.metering.TenantUsageRecorder usageRecorder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long requestSign(Long contractId, HrContractSignaturePayload payload) {
        if (contractId == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "contractId 不能为空");
        }
        HrEmployeeContract contract = employeeContractMapper.selectById(contractId);
        Long tenantId = currentTenantId();
        if (contract == null || Integer.valueOf(1).equals(contract.getDeleted())
                || !Objects.equals(contract.getTenantId(), tenantId)) {
            throw new HrBusinessException("CONTRACT_NOT_FOUND", "合同不存在：" + contractId);
        }
        essSupport.assertOwner(contract.getEmployeeId());
        assertRequestable(contract);
        Long employeeId = contract.getEmployeeId();
        resolveSignerUserId(tenantId, employeeId);

        LocalDateTime now = LocalDateTime.now();
        HrContractSignature signature = new HrContractSignature();
        signature.setTenantId(tenantId);
        signature.setContractId(contractId);
        signature.setSignerType("EMPLOYEE");
        signature.setSignerId(employeeId);
        signature.setSignMethod(StringUtils.hasText(payload == null ? null : payload.getSignMethod())
                ? payload.getSignMethod() : "E_SIGN");
        signature.setSignStatus("PENDING");
        signature.setExpireTime(now.plusDays(runtimeSysConfigService.getInt(
                SysConfigKeys.HR_CONTRACT_DEFAULT_EXPIRE_DAYS,
                7)));
        signature.setRemark(payload == null ? null : payload.getRemark());
        signature.setDeleted(0);
        signature.setCreateBy(currentUserName());
        signature.setUpdateBy(currentUserName());
        contractSignatureMapper.insert(signature);

        employeeContractMapper.updateSignStatus(tenantId, contractId, "PENDING", null, now);
        HrContractSignatureSubmittedEvent event = new HrContractSignatureSubmittedEvent();
        event.setSignatureId(signature.getId());
        event.setContractId(contractId);
        event.setSubmittedAt(now);
        publishContractSignatureSubmittedEvent(signature, event);
        log.info("合同签署申请已发起，contractId: {}, signatureId: {}", contractId, signature.getId());
        return signature.getId();
    }

    @Override
    @Audit(name = "取消合同签署", highRisk = true)
    public void cancel(Long id) {
        HrContractSignature signature = loadSignature(id);
        essSupport.assertOwner(signature.getSignerId());
        if (!CANCELABLE_STATUS.contains(String.valueOf(signature.getSignStatus()).toUpperCase())) {
            throw new HrBusinessException("STATUS_NOT_CANCELABLE",
                    "当前签署状态 " + signature.getSignStatus() + " 不允许撤销");
        }
        cancelWorkflowIfNeeded(signature, signature.getProcessInstanceId());
        markCancelled(signature);
    }

    private void cancelWorkflowIfNeeded(HrContractSignature signature, String processInstanceId) {
        if (!StringUtils.hasText(processInstanceId)) {
            return;
        }
        R<Void> cancelResult = workflowServiceClient.cancelProcess(
                signature.getTenantId(), processInstanceId, "HR_CONTRACT_SIGN", signature.getId());
        if (cancelResult == null || !cancelResult.isSuccess()) {
            String msg = cancelResult == null ? "Workflow 服务无响应" : cancelResult.getMsg();
            throw new HrBusinessException("WORKFLOW_CANCEL_FAILED", "撤销合同签署流程失败：" + msg);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    protected void markCancelled(HrContractSignature signature) {
        LocalDateTime now = LocalDateTime.now();
        Long tenantId = currentTenantId();
        contractSignatureMapper.markCancelled(tenantId, signature.getId(), currentUserName(), now);
        employeeContractMapper.updateSignStatus(tenantId, signature.getContractId(), "UNSIGNED", null, now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onSigned(Long id) {
        HrContractSignature signature = loadSignature(id);
        LocalDateTime now = LocalDateTime.now();
        Long tenantId = currentTenantId();
        contractSignatureMapper.markSigned(tenantId, id, now, now);
        employeeContractMapper.updateSignStatus(tenantId, signature.getContractId(), "SIGNED", now, now);
        log.info("合同签署完成回写，signatureId: {}, contractId: {}", id, signature.getContractId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncContractSignStatus(Long id, String signStatus) {
        HrContractSignature signature = loadSignature(id);
        String normalizedStatus = normalizeStatus(signStatus);
        employeeContractMapper.updateSignStatus(
                currentTenantId(), signature.getContractId(), normalizedStatus, null, LocalDateTime.now());
    }

    @Override
    @Audit(name = "发送劳动合同电子签OTP验证码", highRisk = true)
    public HrContractOtpVO sendSignOtp(Long id) {
        HrContractSignature signature = loadSignature(id);
        essSupport.assertOwner(signature.getSignerId());
        if ("SIGNED".equalsIgnoreCase(signature.getSignStatus())) {
            throw new HrBusinessException("CONTRACT_ALREADY_SIGNED", "该劳动合同已完成电子签署");
        }
        HrEmployee emp = employeeMapper.selectById(signature.getSignerId());
        String contact = emp != null && StringUtils.hasText(emp.getPhone())
                ? emp.getPhone() : (emp != null ? emp.getEmail() : "");
        String bizKey = hrOtpBizKey(signature.getTenantId(), signature.getId());
        EsignOtpService.OtpIssueResult issued = esignOtpService.issueOtp(bizKey, contact, 300);
        log.info("HR劳动合同电子签OTP已签发: signatureId={}, contractId={}, target={}",
                id, signature.getContractId(), issued.maskedRecipient());
        return new HrContractOtpVO(signature.getId(), issued.maskedRecipient(), issued.expiresAt());
    }

    @Override
    @Audit(name = "执行劳动合同OTP意愿核验与PDF电子签章", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public HrContractEsignResultVO completeEsignWithOtp(Long id, String otpCode, Float coordX, Float coordY, String clientIp) {
        HrContractSignature signature = loadSignature(id);
        essSupport.assertOwner(signature.getSignerId());
        if ("SIGNED".equalsIgnoreCase(signature.getSignStatus())) {
            throw new HrBusinessException("CONTRACT_ALREADY_SIGNED", "该劳动合同已完成电子签署");
        }
        if (signature.getExpireTime() != null && signature.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new HrBusinessException("CONTRACT_SIGN_EXPIRED", "电子签署链接已过期，请重新发起");
        }
        String bizKey = hrOtpBizKey(signature.getTenantId(), signature.getId());
        esignOtpService.verifyAndConsumeOtp(bizKey, otpCode);

        HrEmployeeContract contract = employeeContractMapper.selectById(signature.getContractId());
        HrEmployee employee = employeeMapper.selectById(signature.getSignerId());
        String signerName = employee != null && StringUtils.hasText(employee.getName())
                ? employee.getName() : "Employee-" + signature.getSignerId();
        byte[] basePdf = esignEngine.renderHtmlToBasePdf(buildLaborContractHtml(contract, employee));

        EsignStampRequest stampReq = new EsignStampRequest();
        stampReq.setDocumentTitle("Employment Contract");
        stampReq.setDocumentNo(contract != null ? contract.getContractNo() : "HR-HT-" + signature.getContractId());
        stampReq.setSignerName(signerName);
        stampReq.setSignerRole("EMPLOYEE");
        stampReq.setSealLabel("HR LABOR E-SIGN");
        stampReq.setPage(0);
        stampReq.setCoordX(coordX == null ? 360f : coordX);
        stampReq.setCoordY(coordY == null ? 72f : coordY);
        stampReq.setSignIp(StringUtils.hasText(clientIp) ? clientIp : "127.0.0.1");
        stampReq.setOtpVerified(true);

        EsignDocumentResult stamped = esignEngine.stampAndHash(basePdf, stampReq);
        LocalDateTime now = stamped.getSignedAt();
        Long tenantId = signature.getTenantId();
        contractSignatureMapper.markEsigned(
                tenantId, id, stamped.getTransactionId(), stamped.getDocumentSha256(),
                stampReq.getSignIp(), now, now);
        employeeContractMapper.updateSignStatus(tenantId, signature.getContractId(), "SIGNED", now, now);
        if (usageRecorder != null) {
            usageRecorder.increment(tenantId,
                    com.cloudflow.common.redis.metering.TenantUsageRecorder.METRIC_ESIGN_ENVELOPES, 1L);
        }

        return new HrContractEsignResultVO(
                id,
                signature.getContractId(),
                stamped.getProvider(),
                stamped.getTransactionId(),
                stamped.getDocumentSha256(),
                true,
                now);
    }

    @Override
    public byte[] renderSignedContractPdf(Long id) {
        HrContractSignature signature = loadSignature(id);
        essSupport.assertOwner(signature.getSignerId());
        HrEmployeeContract contract = employeeContractMapper.selectById(signature.getContractId());
        HrEmployee employee = employeeMapper.selectById(signature.getSignerId());
        byte[] basePdf = esignEngine.renderHtmlToBasePdf(buildLaborContractHtml(contract, employee));
        if (!"SIGNED".equalsIgnoreCase(signature.getSignStatus())) {
            return basePdf;
        }
        EsignStampRequest stampReq = new EsignStampRequest();
        stampReq.setDocumentTitle("Employment Contract");
        stampReq.setDocumentNo(contract != null ? contract.getContractNo() : "HR-HT-" + signature.getContractId());
        stampReq.setSignerName(employee != null && StringUtils.hasText(employee.getName()) ? employee.getName() : "Employee");
        stampReq.setSignerRole("EMPLOYEE");
        stampReq.setSealLabel("HR LABOR E-SIGN");
        stampReq.setTransactionId(signature.getEsignTransactionId());
        stampReq.setOtpVerified(Integer.valueOf(1).equals(signature.getOtpVerifiedFlag()));
        stampReq.setSignIp(signature.getIpAddress());
        return esignEngine.stampAndHash(basePdf, stampReq).getSignedPdfBytes();
    }

    public static String hrOtpBizKey(Long tenantId, Long signatureId) {
        return "HR_CONTRACT_SIGN:" + tenantId + ":" + signatureId;
    }

    public static String buildLaborContractHtml(HrEmployeeContract contract, HrEmployee employee) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset=\"UTF-8\"/><style>")
                .append("body{font-family:sans-serif;font-size:12px;color:#111827;padding:28px;line-height:1.8;}")
                .append("h1{font-size:18px;border-bottom:2px solid #1f2937;padding-bottom:8px;}")
                .append(".card{border:1px solid #d1d5db;padding:12px;margin:14px 0;background:#f9fafb;}")
                .append("</style></head><body>");
        sb.append("<h1>EMPLOYMENT CONTRACT / LABOR AGREEMENT</h1>");
        sb.append("<div class=\"card\">")
                .append("Contract No: ").append(esc(contract == null ? null : contract.getContractNo())).append("<br/>")
                .append("Contract Type: ").append(esc(contract == null ? null : contract.getContractType())).append("<br/>")
                .append("Employee No: ").append(esc(employee == null ? null : employee.getEmployeeNo())).append("<br/>")
                .append("Employee Name: ").append(esc(employee == null ? null : employee.getName())).append("<br/>")
                .append("Term: ").append(contract == null || contract.getStartDate() == null ? "-" : contract.getStartDate())
                .append(" to ").append(contract == null || contract.getEndDate() == null ? "Open-Ended" : contract.getEndDate())
                .append("</div>");
        sb.append("<p>Both parties confirm agreement to the employment terms, compensation, confidentiality, and statutory social security obligations under the Labor Contract Law.</p>");
        sb.append("<div style=\"height:120px;margin-top:24px;border-top:1px dashed #9ca3af;padding-top:12px;\">Employee Electronic Signature Block</div>");
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String esc(String val) {
        if (val == null) {
            return "-";
        }
        return val.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public void startContractSignatureWorkflow(HrContractSignature signature) {
        HrEmployeeContract contract = employeeContractMapper.selectById(signature.getContractId());
        Long signerUserId = resolveSignerUserId(signature.getTenantId(), signature.getSignerId());
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(signature.getTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_CONTRACT_SIGN_PROCESS_KEY,
                "wf_hr_contract_sign"));
        dto.setBusinessType("HR_CONTRACT_SIGN");
        dto.setBusinessId(signature.getId());
        dto.setBusinessNo(String.valueOf(signature.getContractId()));
        dto.setProcessTitle("员工电子合同签署-合同 " + signature.getContractId());
        dto.setStartUserId(signerUserId);
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("contractId", signature.getContractId());
        vars.put("contractType", contract == null ? null : contract.getContractType());
        vars.put("employeeId", signature.getSignerId());
        vars.put("signMethod", signature.getSignMethod());
        dto.setVariables(vars);

        R<String> response = workflowServiceClient.startProcess(dto);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "合同签署流程启动失败：" + msg);
        }
        contractSignatureMapper.bindProcessInstanceIfEmpty(
                signature.getTenantId(), signature.getId(), response.getData(), LocalDateTime.now());
        log.info("合同签署申请已发起，contractId: {}, signatureId: {}, processInstanceId: {}",
                signature.getContractId(), signature.getId(), response.getData());
    }

    private Long resolveSignerUserId(Long tenantId, Long employeeId) {
        HrEmployee employee = employeeId == null ? null : employeeMapper.selectById(employeeId);
        if (employee == null || Integer.valueOf(1).equals(employee.getDeleted())
                || !Objects.equals(employee.getTenantId(), tenantId)) {
            throw new HrBusinessException("EMPLOYEE_NOT_FOUND", "签署员工档案不存在");
        }
        Long signerUserId = employee.getUserId();
        if (signerUserId == null || signerUserId <= 0) {
            throw new HrBusinessException("EMPLOYEE_ACCOUNT_NOT_BOUND", "签署员工未绑定登录账号，无法发起电子合同签署流程");
        }
        return signerUserId;
    }

    private HrContractSignature loadSignature(Long id) {
        if (id == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "签署记录 ID 不能为空");
        }
        HrContractSignature signature = contractSignatureMapper.selectById(id);
        if (signature == null || Integer.valueOf(1).equals(signature.getDeleted())
                || !Objects.equals(signature.getTenantId(), currentTenantId())) {
            throw new HrBusinessException("CONTRACT_SIGNATURE_NOT_FOUND", "签署记录不存在：" + id);
        }
        return signature;
    }

    private void assertRequestable(HrEmployeeContract contract) {
        String contractStatus = normalizeStatus(contract.getStatus());
        if (CLOSED_CONTRACT_STATUS.contains(contractStatus)
                || (contract.getEndDate() != null && contract.getEndDate().isBefore(LocalDate.now()))) {
            throw new HrBusinessException("CONTRACT_EXPIRED",
                    "合同已到期或终止，不允许发起签署：" + contract.getId());
        }
        String signStatus = normalizeStatus(contract.getSignStatus());
        if (StringUtils.hasText(signStatus) && !REQUESTABLE_SIGN_STATUS.contains(signStatus)) {
            throw new HrBusinessException("CONTRACT_SIGN_STATUS_INVALID",
                    "当前签署状态不允许重新发起：" + signStatus);
        }
    }

    private String normalizeStatus(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : "";
    }

    private Long currentTenantId() {
        Long tid = TenantContext.getTenantId();
        if (tid != null) {
            return tid;
        }
        tid = UserContext.getTenantId();
        return tid == null ? 100000L : tid;
    }

    private String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    private void publishContractSignatureSubmittedEvent(HrContractSignature signature,
                                                        HrContractSignatureSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("HR_CONTRACT_SIGNATURE_SUBMITTED")
                    .sourceModule("cloudflow-hr")
                    .sourceId(signature.getId())
                    .tenantId(signature.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "合同签署流程事件发布失败");
        }
    }
}
