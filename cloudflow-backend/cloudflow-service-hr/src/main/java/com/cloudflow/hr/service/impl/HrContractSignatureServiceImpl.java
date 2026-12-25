package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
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
