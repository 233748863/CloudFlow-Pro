package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.printing.PrintData;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.service.form.FormPermissionProjector;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 通用套打字段权限裁剪与电子签名图注入服务（支持 WORKFLOW_INSTANCE 及全量 50 类业务单据）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowPrintService {

    private final WfInstanceMapper instanceMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final FormSchemaValidator schemaValidator;
    private final FormPermissionProjector permissionProjector;
    private final ObjectMapper objectMapper;

    public Map<String, Object> filter(PrintData data) {
        if (data == null || UserContext.getUserId() == null || UserContext.getTenantId() == null
                || !Objects.equals(UserContext.getTenantId(), data.tenantId())
                || data.values() == null || data.instanceId() == null || data.instanceId().isBlank()) {
            throw new ServiceException("打印流程与业务记录不匹配或无权访问", 403);
        }
        WfInstance instance = instanceMapper.selectByTenantAndId(data.tenantId(), data.instanceId());
        if (instance == null) {
            throw new ServiceException("打印流程与业务记录不匹配或无权访问", 403);
        }
        if (!"WORKFLOW_INSTANCE".equalsIgnoreCase(data.bizType())
                && data.businessKey() != null && !data.businessKey().isBlank()
                && !Objects.equals(instance.getBusinessKey(), data.businessKey())
                && !Objects.equals(String.valueOf(instance.getBusinessId()), data.bizId())) {
            throw new ServiceException("打印流程与业务记录不匹配或无权访问", 403);
        }

        FormSchemaDsl schema = new FormSchemaDsl();
        if (instance.getFormId() != null) {
            WfFormVersion fv = instance.getFormVersionNo() != null
                    ? formVersionMapper.selectByFormAndVersion(data.tenantId(), instance.getFormId(), instance.getFormVersionNo())
                    : formVersionMapper.selectLatestByFormId(data.tenantId(), instance.getFormId());
            if (fv != null) {
                schema = schemaValidator.parse(fv.getSchemaJson());
            }
        }
        Map<String, FieldPermissionVO> perms = permissionProjector.resolvePermissions(
                data.tenantId(), instance.getDefinitionVersionId(), FormPermissionProjector.START_NODE_KEY, schema, false);

        Map<String, Object> source = new LinkedHashMap<>(readMap(instance.getFormDataJson()));
        source.putAll(data.values());
        Map<String, Object> visible = permissionProjector.projectData(source, perms);
        visible.keySet().retainAll(data.values().keySet());

        // 自动带入审批节点留痕的电子手写签名图供打印模板渲染
        List<WfTaskActionLog> logs = actionLogMapper.selectByInstanceId(data.tenantId(), instance.getInstanceId());
        List<Map<String, Object>> signatures = new ArrayList<>();
        for (WfTaskActionLog log : logs) {
            if (log.getSignatureFileId() != null && !log.getSignatureFileId().isBlank()) {
                Map<String, Object> sig = new LinkedHashMap<>();
                sig.put("nodeName", log.getNodeName());
                sig.put("operatorName", log.getOperatorName());
                sig.put("signatureFileId", log.getSignatureFileId());
                sig.put("signedAt", log.getCreateTime());
                signatures.add(sig);
            }
        }
        if (!signatures.isEmpty()) {
            visible.put("_approvalSignatures", signatures);
        }
        if (instance.getFormId() != null && "CERTIFICATE".equals(data.bizType())) {
            visible.remove("body");
        }
        return visible;
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }
}
