package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.security.oauth2.OAuthResources;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.service.form.FormPermissionProjector;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 第三方 OAuth2 受限读取流程实例服务（服务端按字段权限裁剪）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowOAuthResourceService {

    private final WfInstanceMapper instanceMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final FormSchemaValidator schemaValidator;
    private final FormPermissionProjector permissionProjector;
    private final ObjectMapper objectMapper;

    public OAuthResources.Instance readInstance(String instanceId) {
        Long tenantId = UserContext.getTenantId();
        WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, instanceId);
        if (inst == null) {
            throw WorkflowException.notFound("流程实例不存在: " + instanceId);
        }
        Map<String, Object> visible = Map.of();
        String formState = "UNDECLARED";
        if (inst.getFormId() != null) {
            WfFormVersion fv = inst.getFormVersionNo() != null
                    ? formVersionMapper.selectByFormAndVersion(tenantId, inst.getFormId(), inst.getFormVersionNo())
                    : formVersionMapper.selectLatestByFormId(tenantId, inst.getFormId());
            if (fv != null) {
                formState = "DECLARED";
                FormSchemaDsl schema = schemaValidator.parse(fv.getSchemaJson());
                Map<String, FieldPermissionVO> perms = permissionProjector.resolvePermissions(
                        tenantId, inst.getDefinitionVersionId(), FormPermissionProjector.START_NODE_KEY, schema, false);
                visible = permissionProjector.projectData(readMap(inst.getFormDataJson()), perms);
            }
        }
        return new OAuthResources.Instance(
                inst.getInstanceId(),
                inst.getProcessNo(),
                inst.getTitle(),
                inst.getStatus(),
                inst.getStartTime(),
                inst.getEndTime(),
                formState,
                visible);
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
