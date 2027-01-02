package com.cloudflow.auth.automation.engine;

import com.cloudflow.auth.automation.client.AutoCrmClient;
import com.cloudflow.auth.automation.client.AutoOaClient;
import com.cloudflow.auth.automation.client.AutoWorkflowClient;
import com.cloudflow.auth.automation.dto.AutoFlowStepDTO;
import com.cloudflow.auth.automation.entity.SysAutoRule;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 自动化引擎跨模块真实动作执行器：通过内部 Feign 真实调用 Workflow / OA / CRM，替代内存假返回。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoCrossModuleActionDispatcher {

    private static final String INNER_CALL = "true";
    private static final String FROM_SERVICE = "cloudflow-auth";

    private final AutoWorkflowClient workflowClient;
    private final AutoOaClient oaClient;
    private final AutoCrmClient crmClient;

    public ActionDispatchResult dispatch(
            SysAutoRule rule,
            String nodeType,
            AutoFlowStepDTO step,
            String renderedTitle,
            String renderedContent,
            JsonNode payloadRoot,
            AutoExecutionContext context) {
        Long tenantId = rule.getTenantId();
        return switch (nodeType) {
            case "START_WORKFLOW_INSTANCE" -> startWorkflow(tenantId, rule, step, renderedTitle, renderedContent, payloadRoot, context);
            case "CREATE_OA_PROJECT_OR_TASK" -> createOaProject(tenantId, rule, step, renderedTitle, renderedContent, payloadRoot);
            case "CREATE_CRM_ACTIVITY_OR_ENROLL" -> createCrmActivity(tenantId, rule, step, renderedTitle, renderedContent, payloadRoot);
            default -> ActionDispatchResult.failed("不支持的跨模块动作类型: " + nodeType);
        };
    }

    private ActionDispatchResult startWorkflow(
            Long tenantId,
            SysAutoRule rule,
            AutoFlowStepDTO step,
            String renderedTitle,
            String renderedContent,
            JsonNode payloadRoot,
            AutoExecutionContext context) {
        String processKey = step.getTargetAction();
        if (processKey == null || processKey.isBlank()) {
            return ActionDispatchResult.failed("START_WORKFLOW_INSTANCE 必须配置目标流程编码(targetAction)");
        }
        AutoWorkflowClient.StartProcessPayload req = new AutoWorkflowClient.StartProcessPayload();
        req.setTenantId(tenantId);
        req.setProcessDefKey(processKey.trim());
        req.setBusinessKey("AUTO:" + rule.getRuleCode() + ":" + context.getTraceId());
        req.setStartUserId(readLong(payloadRoot, "ownerId", "userId", 1L));
        req.setStartUserName(readText(payloadRoot, "ownerName", "userName", "系统自动化"));
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("title", renderedTitle != null && !renderedTitle.isBlank() ? renderedTitle : rule.getRuleName());
        variables.put("summary", renderedContent != null ? renderedContent : "");
        variables.put("traceId", context.getTraceId());
        variables.put("ruleCode", rule.getRuleCode());
        if (payloadRoot != null && payloadRoot.isObject()) {
            payloadRoot.fields().forEachRemaining(entry -> {
                if (entry.getValue().isValueNode()) {
                    variables.putIfAbsent(entry.getKey(), entry.getValue().asText());
                }
            });
        }
        req.setVariables(variables);
        R<ProcessStartResult> resp = workflowClient.startProcess(INNER_CALL, FROM_SERVICE, tenantId, req);
        if (resp == null || !resp.isSuccess() || resp.getData() == null) {
            return ActionDispatchResult.failed("触发工作流失败: " + (resp == null ? "null" : resp.getMsg()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("executed", Boolean.TRUE);
        out.put("processDefKey", processKey.trim());
        out.put("instanceId", resp.getData().getInstanceId());
        return ActionDispatchResult.succeeded(out);
    }

    private ActionDispatchResult createOaProject(
            Long tenantId,
            SysAutoRule rule,
            AutoFlowStepDTO step,
            String renderedTitle,
            String renderedContent,
            JsonNode payloadRoot) {
        AutoOaClient.ProjectDraftPayload req = new AutoOaClient.ProjectDraftPayload();
        req.setProjectName(renderedTitle != null && !renderedTitle.isBlank() ? renderedTitle : rule.getRuleName() + " 交付项目");
        req.setProjectType(step.getTargetAction() != null && !step.getTargetAction().isBlank() ? step.getTargetAction().trim() : "DELIVERY");
        req.setCustomerId(readLongOrNull(payloadRoot, "customerId"));
        req.setCustomerName(readText(payloadRoot, "customerName", null, null));
        req.setContractId(readLongOrNull(payloadRoot, "contractId"));
        req.setContractNo(readText(payloadRoot, "contractNo", null, null));
        req.setOwnerId(readLong(payloadRoot, "ownerId", "userId", 1L));
        req.setOwnerName(readText(payloadRoot, "ownerName", "userName", "系统自动化"));
        req.setStartDate(LocalDate.now());
        req.setEndDate(LocalDate.now().plusDays(30));
        req.setBudgetAmount(readDecimal(payloadRoot, "amount", "totalAmount"));
        req.setPriority("MEDIUM");
        req.setStatus("PLANNING");
        req.setSourceType("AUTOMATION_RULE");
        req.setSourceId(rule.getRuleId());
        req.setSourceName(rule.getRuleName());
        req.setRemark(renderedContent != null ? renderedContent : "由自动化规则 " + rule.getRuleCode() + " 自动创建");

        R<Long> resp = oaClient.createProject(INNER_CALL, FROM_SERVICE, tenantId, req);
        if (resp == null || !resp.isSuccess() || resp.getData() == null) {
            return ActionDispatchResult.failed("自动创建 OA 项目失败: " + (resp == null ? "null" : resp.getMsg()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("executed", Boolean.TRUE);
        out.put("projectId", resp.getData());
        return ActionDispatchResult.succeeded(out);
    }

    private ActionDispatchResult createCrmActivity(
            Long tenantId,
            SysAutoRule rule,
            AutoFlowStepDTO step,
            String renderedTitle,
            String renderedContent,
            JsonNode payloadRoot) {
        AutoCrmClient.AutomationActivityPayload req = new AutoCrmClient.AutomationActivityPayload(
                tenantId,
                readLongOrNull(payloadRoot, "customerId"),
                readText(payloadRoot, "customerName", null, null),
                renderedTitle != null && !renderedTitle.isBlank() ? renderedTitle : rule.getRuleName() + " 跟进任务",
                renderedContent != null ? renderedContent : "由自动化规则 " + rule.getRuleCode() + " 自动派发",
                readLong(payloadRoot, "ownerId", "userId", 1L),
                readText(payloadRoot, "ownerName", "userName", "系统自动化"));
        R<Long> resp = crmClient.createActivity(INNER_CALL, FROM_SERVICE, tenantId, req);
        if (resp == null || !resp.isSuccess() || resp.getData() == null) {
            return ActionDispatchResult.failed("自动创建 CRM 跟进任务失败: " + (resp == null ? "null" : resp.getMsg()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("executed", Boolean.TRUE);
        out.put("activityId", resp.getData());
        return ActionDispatchResult.succeeded(out);
    }

    private static Long readLongOrNull(JsonNode root, String field) {
        if (root == null || !root.hasNonNull(field)) {
            return null;
        }
        JsonNode node = root.get(field);
        if (node.isNumber()) {
            return node.asLong();
        }
        try {
            return Long.parseLong(node.asText().trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private static Long readLong(JsonNode root, String first, String second, Long fallback) {
        Long val = readLongOrNull(root, first);
        if (val != null) {
            return val;
        }
        if (second != null) {
            val = readLongOrNull(root, second);
            if (val != null) {
                return val;
            }
        }
        return fallback;
    }

    private static String readText(JsonNode root, String first, String second, String fallback) {
        if (root != null && first != null && root.hasNonNull(first)) {
            String t = root.get(first).asText();
            if (t != null && !t.isBlank()) {
                return t.trim();
            }
        }
        if (root != null && second != null && root.hasNonNull(second)) {
            String t = root.get(second).asText();
            if (t != null && !t.isBlank()) {
                return t.trim();
            }
        }
        return fallback;
    }

    private static BigDecimal readDecimal(JsonNode root, String first, String second) {
        for (String key : new String[]{first, second}) {
            if (root != null && key != null && root.hasNonNull(key)) {
                try {
                    return new BigDecimal(root.get(key).asText().trim());
                } catch (Exception ignored) {
                    // ignore non-numeric
                }
            }
        }
        return BigDecimal.ZERO;
    }

    public record ActionDispatchResult(boolean success, Map<String, Object> output, String errorMessage) {
        public static ActionDispatchResult succeeded(Map<String, Object> output) {
            return new ActionDispatchResult(true, output, null);
        }

        public static ActionDispatchResult failed(String errorMessage) {
            return new ActionDispatchResult(false, Map.of("executed", Boolean.FALSE), errorMessage);
        }
    }
}
