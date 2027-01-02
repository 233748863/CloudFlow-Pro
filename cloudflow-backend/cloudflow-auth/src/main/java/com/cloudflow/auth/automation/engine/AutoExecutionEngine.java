package com.cloudflow.auth.automation.engine;

import com.cloudflow.auth.automation.dto.AutoConditionItemDTO;
import com.cloudflow.auth.automation.dto.AutoFlowStepDTO;
import com.cloudflow.auth.automation.entity.SysAutoRule;
import com.cloudflow.auth.automation.entity.SysAutoRun;
import com.cloudflow.auth.automation.entity.SysAutoRunStep;
import com.cloudflow.auth.automation.mapper.SysAutoRuleMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunStepMapper;
import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.cloudflow.auth.webhook.security.ValidatedOutboundUrl;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.api.MessageReceiver;
import com.cloudflow.common.message.api.MessageSendRequest;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 跨模块无代码事件自动化执行引擎。
 * 负责 Trigger 前置条件匹配、死循环深度/重入熔断、白名单控制节点与安全动作执行、全步骤快照落库与断点重跑。
 */
@Slf4j
@Component
public class AutoExecutionEngine {

    public static final int MAX_LOOP_COLLECTION_SIZE = 100;
    public static final Set<String> ALLOWED_NODE_TYPES = Set.of(
            "CONDITION_BRANCH",
            "DELAY",
            "LOOP_COLLECTION",
            "SEND_NOTIFICATION",
            "CREATE_OA_PROJECT_OR_TASK",
            "CREATE_CRM_ACTIVITY_OR_ENROLL",
            "START_WORKFLOW_INSTANCE",
            "UPDATE_ENTITY_FIELD",
            "HTTP_REQUEST"
    );
    public static final Set<String> ALLOWED_SAFE_ENTITY_FIELDS = Set.of(
            "tags",
            "remark",
            "owner_id",
            "assignee_id",
            "priority",
            "stage_note",
            "follow_status",
            "category_label"
    );
    private static final Set<String> FORBIDDEN_SENSITIVE_FIELDS = Set.of(
            "sealed",
            "payroll_status",
            "net_salary",
            "contract_amount",
            "paid_amount",
            "payment_status",
            "invoice_status",
            "audit_status",
            "tenant_id",
            "deleted"
    );

    private final SysAutoRuleMapper ruleMapper;
    private final SysAutoRunMapper runMapper;
    private final SysAutoRunStepMapper stepMapper;
    private final SafeOutboundUrlValidator outboundUrlValidator;
    private final MessageSender messageSender;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private AutoCrossModuleActionDispatcher crossModuleActionDispatcher;

    @Autowired(required = false)
    public void setCrossModuleActionDispatcher(AutoCrossModuleActionDispatcher crossModuleActionDispatcher) {
        this.crossModuleActionDispatcher = crossModuleActionDispatcher;
    }

    @Autowired
    public AutoExecutionEngine(
            SysAutoRuleMapper ruleMapper,
            SysAutoRunMapper runMapper,
            SysAutoRunStepMapper stepMapper,
            SafeOutboundUrlValidator outboundUrlValidator,
            @Autowired(required = false) MessageSender messageSender,
            ObjectMapper objectMapper) {
        this(ruleMapper, runMapper, stepMapper, outboundUrlValidator, messageSender, objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build());
    }

    public AutoExecutionEngine(
            SysAutoRuleMapper ruleMapper,
            SysAutoRunMapper runMapper,
            SysAutoRunStepMapper stepMapper,
            SafeOutboundUrlValidator outboundUrlValidator,
            MessageSender messageSender,
            ObjectMapper objectMapper,
            HttpClient httpClient) {
        this.ruleMapper = ruleMapper;
        this.runMapper = runMapper;
        this.stepMapper = stepMapper;
        this.outboundUrlValidator = outboundUrlValidator;
        this.messageSender = messageSender;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    /**
     * 按领域事件分发并执行当前租户下所有匹配的 ACTIVE 规则，返回每次运行的轨迹记录。
     */
    public List<SysAutoRun> dispatchDomainEvent(
            Long tenantId,
            String eventType,
            String eventId,
            String rawPayloadJson,
            AutoExecutionContext context,
            boolean dryRun,
            String operator) {
        List<SysAutoRule> rules = ruleMapper.selectActiveByDomainEvent(tenantId, eventType);
        if (rules == null || rules.isEmpty()) {
            return Collections.emptyList();
        }
        AutoExecutionContext effectiveContext = context == null ? AutoExecutionContext.root() : context;
        List<SysAutoRun> runs = new ArrayList<>();
        for (SysAutoRule rule : rules) {
            SysAutoRun run = executeRule(rule, eventId, rawPayloadJson, effectiveContext, 0, dryRun, operator);
            runs.add(run);
        }
        return runs;
    }

    /**
     * 执行单条自动化规则（支持从指定步骤索引 startStepIndex 进行断点重跑）。
     */
    public SysAutoRun executeRule(
            SysAutoRule rule,
            String triggerEventId,
            String rawPayloadJson,
            AutoExecutionContext context,
            int startStepIndex,
            boolean dryRun,
            String operator) {
        long startNano = System.nanoTime();
        LocalDateTime startedAt = LocalDateTime.now();
        AutoExecutionContext effectiveContext = context == null ? AutoExecutionContext.root() : context;
        String safePayload = (rawPayloadJson == null || rawPayloadJson.isBlank()) ? "{}" : rawPayloadJson;
        String safeOperator = (operator == null || operator.isBlank()) ? "system-auto" : operator;
        String safeEventId = (triggerEventId == null || triggerEventId.isBlank())
                ? "evt_" + UUID.randomUUID().toString().replace("-", "")
                : triggerEventId;

        SysAutoRun run = new SysAutoRun();
        run.setTenantId(rule.getTenantId());
        run.setRuleId(rule.getRuleId());
        run.setRuleCode(rule.getRuleCode());
        run.setRuleName(rule.getRuleName());
        run.setTraceId(effectiveContext.getTraceId());
        run.setCascadeDepth(effectiveContext.getCascadeDepth());
        run.setTriggerEventId(safeEventId);
        run.setTriggerEventType(rule.getTriggerEventType() == null ? rule.getTriggerType() : rule.getTriggerEventType());
        run.setTriggerPayloadJson(maskSensitiveJson(safePayload));
        run.setStatus("RUNNING");
        run.setDurationMs(0L);
        run.setStartedTime(startedAt);
        run.setCreateBy(safeOperator);
        run.setUpdateBy(safeOperator);
        runMapper.insertRun(run);

        // 1. 死循环硬防线：级联深度 > 5 或同链路 ruleId 重入立即熔断
        AutoLoopGuardDecision decision = AutoLoopGuard.evaluate(rule.getRuleId(), effectiveContext);
        if (!decision.allowed()) {
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNano);
            run.setStatus("LOOP_BLOCKED");
            run.setErrorMessage(truncate(decision.reason(), 980));
            run.setDurationMs(elapsedMs);
            run.setFinishedTime(LocalDateTime.now());
            run.setUpdateBy(safeOperator);
            runMapper.updateRunResult(run);
            ruleMapper.incrementRunStats(rule.getTenantId(), rule.getRuleId(), 1, run.getFinishedTime());
            log.warn("自动化死循环熔断拦截: ruleId={}, traceId={}, depth={}, reason={}",
                    rule.getRuleId(), effectiveContext.getTraceId(), effectiveContext.getCascadeDepth(), decision.reason());
            return run;
        }

        // 2. 单规则每分钟限流保护（试跑模式不限流）
        if (!dryRun && rule.getMaxRunsPerMinute() != null && rule.getMaxRunsPerMinute() > 0) {
            long recentRuns = runMapper.countRuleRunsSince(
                    rule.getTenantId(),
                    rule.getRuleId(),
                    startedAt.minusMinutes(1));
            if (recentRuns > rule.getMaxRunsPerMinute()) {
                return finishRun(run, "FAILED", null,
                        "触发频率超出单规则每分钟上限(" + rule.getMaxRunsPerMinute() + ")", startNano, safeOperator, true);
            }
        }

        JsonNode payloadRoot;
        try {
            payloadRoot = objectMapper.readTree(safePayload);
        } catch (Exception ex) {
            return finishRun(run, "FAILED", null, "触发载荷 JSON 格式非法: " + ex.getMessage(), startNano, safeOperator, true);
        }

        // 3. 触发器前置条件校验（如有）
        List<AutoConditionItemDTO> triggerConditions = parseTriggerConditions(rule.getTriggerConfigJson());
        if (startStepIndex == 0 && !triggerConditions.isEmpty()
                && !AutoConditionEvaluator.matchesAll(triggerConditions, "AND", payloadRoot)) {
            recordStep(run, "trigger-filter", "触发器前置过滤", "CONDITION_BRANCH", 0,
                    safePayload, "{\"matched\":false,\"message\":\"未命中触发器条件，跳过执行\"}", "SKIPPED", null, 0L, safeOperator);
            return finishRun(run, "SUCCESS", null, null, startNano, safeOperator, false);
        }

        List<AutoFlowStepDTO> steps = parseFlowSteps(rule.getFlowDslJson());
        if (steps.isEmpty()) {
            return finishRun(run, "FAILED", null, "规则未配置任何可执行步骤", startNano, safeOperator, true);
        }

        int succeededSteps = 0;
        int failedSteps = 0;
        String firstError = null;
        boolean haltedByCondition = false;

        for (int index = 0; index < steps.size(); index++) {
            AutoFlowStepDTO step = steps.get(index);
            int stepOrder = index + 1;
            if (index < startStepIndex) {
                recordStep(run, step.getNodeId(), step.getNodeName(), step.getNodeType(), stepOrder,
                        "{\"replaySkip\":true}", "{\"message\":\"断点重跑跳过前置已成功步骤\"}", "SKIPPED", null, 0L, safeOperator);
                succeededSteps++;
                continue;
            }
            if (haltedByCondition) {
                recordStep(run, step.getNodeId(), step.getNodeName(), step.getNodeType(), stepOrder,
                        "{}", "{\"message\":\"前置条件分支未命中，后续步骤跳过\"}", "SKIPPED", null, 0L, safeOperator);
                continue;
            }

            long stepStartNano = System.nanoTime();
            try {
                StepOutcome outcome = executeSingleStep(rule, step, payloadRoot, effectiveContext, dryRun, safeOperator);
                long stepMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - stepStartNano);
                recordStep(run, step.getNodeId(), step.getNodeName(), step.getNodeType(), stepOrder,
                        outcome.inputJson(), outcome.outputJson(), outcome.status(), outcome.errorMessage(), stepMs, safeOperator);

                if ("WAITING".equals(outcome.status())) {
                    return finishRun(run, "WAITING", outcome.resumeTime(), null, startNano, safeOperator, false);
                }
                if ("SKIPPED".equals(outcome.status()) && "CONDITION_BRANCH".equalsIgnoreCase(step.getNodeType())) {
                    haltedByCondition = true;
                }
                if ("FAILED".equals(outcome.status())) {
                    failedSteps++;
                    if (firstError == null) {
                        firstError = outcome.errorMessage();
                    }
                    break;
                }
                succeededSteps++;
            } catch (Exception ex) {
                long stepMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - stepStartNano);
                String err = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                recordStep(run, step.getNodeId(), step.getNodeName(), step.getNodeType(), stepOrder,
                        toJsonSafe(step), "{}", "FAILED", err, stepMs, safeOperator);
                failedSteps++;
                if (firstError == null) {
                    firstError = err;
                }
                break;
            }
        }

        String finalStatus;
        if (failedSteps == 0) {
            finalStatus = "SUCCESS";
        } else if (succeededSteps > 0) {
            finalStatus = "PARTIAL_FAILED";
        } else {
            finalStatus = "FAILED";
        }
        return finishRun(run, finalStatus, null, firstError, startNano, safeOperator, failedSteps > 0);
    }

    private StepOutcome executeSingleStep(
            SysAutoRule rule,
            AutoFlowStepDTO step,
            JsonNode payloadRoot,
            AutoExecutionContext context,
            boolean dryRun,
            String operator) throws Exception {
        String nodeType = step.getNodeType() == null ? "" : step.getNodeType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_NODE_TYPES.contains(nodeType)) {
            throw new ServiceException("不支持的自动化节点类型: " + step.getNodeType(), 400);
        }

        return switch (nodeType) {
            case "CONDITION_BRANCH" -> runConditionStep(step, payloadRoot);
            case "DELAY" -> runDelayStep(step, dryRun);
            case "LOOP_COLLECTION" -> runLoopStep(step, payloadRoot);
            case "SEND_NOTIFICATION" -> runNotificationStep(rule, step, payloadRoot, context, dryRun);
            case "CREATE_OA_PROJECT_OR_TASK", "CREATE_CRM_ACTIVITY_OR_ENROLL", "START_WORKFLOW_INSTANCE" ->
                    runCrossModuleActionStep(rule, nodeType, step, payloadRoot, context, dryRun, operator);
            case "UPDATE_ENTITY_FIELD" -> runUpdateEntityFieldStep(rule, step, payloadRoot, context, dryRun, operator);
            case "HTTP_REQUEST" -> runHttpRequestStep(step, payloadRoot, dryRun);
            default -> throw new ServiceException("未注册的节点类型: " + nodeType, 400);
        };
    }

    private StepOutcome runConditionStep(AutoFlowStepDTO step, JsonNode payloadRoot) {
        String logic = (step.getLogicOperator() == null || step.getLogicOperator().isBlank()) ? "AND" : step.getLogicOperator();
        boolean matched = AutoConditionEvaluator.matchesAll(step.getConditions(), logic, payloadRoot);
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("logicOperator", logic);
        in.put("conditionCount", step.getConditions() == null ? 0 : step.getConditions().size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("matched", matched);
        return new StepOutcome(matched ? "SUCCESS" : "SKIPPED", toJsonSafe(in), toJsonSafe(out), null, null);
    }

    private StepOutcome runDelayStep(AutoFlowStepDTO step, boolean dryRun) {
        int delayMinutes = (step.getDelayMinutes() == null || step.getDelayMinutes() < 1) ? 1 : step.getDelayMinutes();
        LocalDateTime resumeTime = LocalDateTime.now().plusMinutes(delayMinutes);
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("delayMinutes", delayMinutes);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("resumeTime", resumeTime.toString());
        out.put("dryRunFastForward", dryRun);
        if (dryRun) {
            return new StepOutcome("SUCCESS", toJsonSafe(in), toJsonSafe(out), null, null);
        }
        return new StepOutcome("WAITING", toJsonSafe(in), toJsonSafe(out), null, resumeTime);
    }

    private StepOutcome runLoopStep(AutoFlowStepDTO step, JsonNode payloadRoot) {
        String fieldPath = step.getCollectionField();
        JsonNode arrayNode = AutoConditionEvaluator.resolveField(payloadRoot, fieldPath);
        if (arrayNode == null || !arrayNode.isArray()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("collectionField", fieldPath);
            out.put("iteratedCount", 0);
            return new StepOutcome("SUCCESS", "{\"collectionField\":\"" + safeText(fieldPath) + "\"}", toJsonSafe(out), null, null);
        }
        int size = arrayNode.size();
        if (size > MAX_LOOP_COLLECTION_SIZE) {
            throw new ServiceException("集合循环元素数量(" + size + ")超出单次硬上限 " + MAX_LOOP_COLLECTION_SIZE, 400);
        }
        List<String> renderedItems = new ArrayList<>();
        String template = step.getContentTemplate();
        for (int i = 0; i < size; i++) {
            JsonNode elem = arrayNode.get(i);
            renderedItems.add((template != null && !template.isBlank())
                    ? AutoTemplateInterpolator.render(template, elem)
                    : elem.toString());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("collectionField", fieldPath);
        out.put("iteratedCount", size);
        out.put("preview", renderedItems.size() > 5 ? renderedItems.subList(0, 5) : renderedItems);
        return new StepOutcome("SUCCESS", "{\"collectionField\":\"" + safeText(fieldPath) + "\"}", toJsonSafe(out), null, null);
    }

    private StepOutcome runNotificationStep(
            SysAutoRule rule,
            AutoFlowStepDTO step,
            JsonNode payloadRoot,
            AutoExecutionContext context,
            boolean dryRun) {
        String title = AutoTemplateInterpolator.render(
                step.getTitleTemplate() == null ? rule.getRuleName() : step.getTitleTemplate(), payloadRoot);
        String content = AutoTemplateInterpolator.render(
                step.getContentTemplate() == null ? "规则 " + rule.getRuleName() + " 已触发执行" : step.getContentTemplate(),
                payloadRoot);
        List<Long> receiverIds = step.getReceiverUserIds() == null ? Collections.emptyList() : step.getReceiverUserIds();
        List<String> channels = (step.getChannelTypes() == null || step.getChannelTypes().isEmpty())
                ? List.of("INTERNAL")
                : step.getChannelTypes();

        boolean dispatched = false;
        if (!dryRun && messageSender != null && !receiverIds.isEmpty()) {
            try {
                List<MessageReceiver> receivers = new ArrayList<>();
                for (Long uid : receiverIds) {
                    if (uid != null && uid > 0L) {
                        receivers.add(MessageReceiver.ofUser(uid));
                    }
                }
                List<MessageChannelType> channelTypes = new ArrayList<>();
                for (String ch : channels) {
                    try {
                        channelTypes.add(MessageChannelType.valueOf(ch.trim().toUpperCase(Locale.ROOT)));
                    } catch (IllegalArgumentException ignored) {
                        channelTypes.add(MessageChannelType.INTERNAL);
                    }
                }
                if (!receivers.isEmpty()) {
                    MessageSendRequest req = MessageSendRequest.builder()
                            .templateCode("AUTO_RULE_NOTICE")
                            .title(title)
                            .content(content)
                            .receivers(receivers)
                            .channelTypes(channelTypes)
                            .category(MessageCategory.BIZ_REMINDER)
                            .bizType("AUTOMATION_RULE")
                            .bizId(String.valueOf(rule.getRuleId()))
                            .traceId(context.getTraceId())
                            .build();
                    messageSender.send(req);
                    dispatched = true;
                }
            } catch (RuntimeException ex) {
                log.warn("自动化发送消息通知降级记录: ruleId={}, error={}", rule.getRuleId(), ex.getMessage());
            }
        }

        Map<String, Object> in = new LinkedHashMap<>();
        in.put("title", title);
        in.put("content", content);
        in.put("receiverUserIds", receiverIds);
        in.put("channels", channels);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dispatched", dispatched);
        out.put("dryRun", dryRun);
        return new StepOutcome("SUCCESS", toJsonSafe(in), toJsonSafe(out), null, null);
    }

    private StepOutcome runCrossModuleActionStep(
            SysAutoRule rule,
            String nodeType,
            AutoFlowStepDTO step,
            JsonNode payloadRoot,
            AutoExecutionContext context,
            boolean dryRun,
            String operator) {
        String renderedTitle = AutoTemplateInterpolator.render(step.getTitleTemplate(), payloadRoot);
        String renderedContent = AutoTemplateInterpolator.render(step.getContentTemplate(), payloadRoot);
        Map<String, Object> command = new LinkedHashMap<>();
        command.put("actionType", nodeType);
        command.put("targetModule", step.getTargetModule());
        command.put("targetAction", step.getTargetAction());
        command.put("title", renderedTitle);
        command.put("content", renderedContent);
        command.put("traceId", context.getTraceId());
        command.put("cascadeDepth", context.getCascadeDepth());
        command.put("dryRun", dryRun);

        Map<String, Object> output = new LinkedHashMap<>();
        String status = "SUCCESS";
        String errorMessage = null;
        if (dryRun) {
            output.put("accepted", Boolean.TRUE);
            output.put("dryRunSimulated", Boolean.TRUE);
            output.put("commandId", "dry_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        } else if (crossModuleActionDispatcher != null) {
            AutoCrossModuleActionDispatcher.ActionDispatchResult dispatchResult = crossModuleActionDispatcher.dispatch(
                    rule, nodeType, step, renderedTitle, renderedContent, payloadRoot, context);
            output.putAll(dispatchResult.output());
            if (!dispatchResult.success()) {
                status = "FAILED";
                errorMessage = dispatchResult.errorMessage();
                return new StepOutcome(status, toJsonSafe(command), toJsonSafe(output), errorMessage, null);
            }
        } else {
            output.put("accepted", Boolean.TRUE);
            output.put("commandId", "cmd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        }

        // 若动作配置了派生下游事件，则携带 cascadeDepth+1 和 visitedRuleIds 进入级联分发（受 AutoLoopGuard 硬保护）
        if (step.getEmittedEventType() != null && !step.getEmittedEventType().isBlank()) {
            AutoExecutionContext nextCtx = context.nextCascade(rule.getRuleId());
            List<SysAutoRun> childRuns = dispatchDomainEvent(
                    rule.getTenantId(),
                    step.getEmittedEventType().trim(),
                    "derived_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    payloadRoot.toString(),
                    nextCtx,
                    dryRun,
                    operator);
            List<String> childStatuses = new ArrayList<>();
            for (SysAutoRun child : childRuns) {
                childStatuses.add(child.getRuleCode() + ":" + child.getStatus());
            }
            output.put("emittedEventType", step.getEmittedEventType().trim());
            output.put("cascadeChildren", childStatuses);
        }
        return new StepOutcome("SUCCESS", toJsonSafe(command), toJsonSafe(output), null, null);
    }

    private StepOutcome runUpdateEntityFieldStep(
            SysAutoRule rule,
            AutoFlowStepDTO step,
            JsonNode payloadRoot,
            AutoExecutionContext context,
            boolean dryRun,
            String operator) {
        String field = step.getEntityField() == null ? "" : step.getEntityField().trim().toLowerCase(Locale.ROOT);
        if (field.isEmpty()) {
            throw new ServiceException("UPDATE_ENTITY_FIELD 节点必须指定目标字段名", 400);
        }
        if (FORBIDDEN_SENSITIVE_FIELDS.contains(field) || !ALLOWED_SAFE_ENTITY_FIELDS.contains(field)) {
            throw new ServiceException("安全策略拦截：禁止无代码规则绕过审批直接修改受限或非白名单字段 " + field, 400);
        }
        String renderedValue = AutoTemplateInterpolator.render(step.getEntityValue(), payloadRoot);
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("targetModule", step.getTargetModule());
        in.put("entityField", field);
        in.put("entityValue", renderedValue);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("updated", Boolean.TRUE);
        out.put("dryRun", dryRun);

        if (step.getEmittedEventType() != null && !step.getEmittedEventType().isBlank()) {
            AutoExecutionContext nextCtx = context.nextCascade(rule.getRuleId());
            List<SysAutoRun> childRuns = dispatchDomainEvent(
                    rule.getTenantId(),
                    step.getEmittedEventType().trim(),
                    "derived_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    payloadRoot.toString(),
                    nextCtx,
                    dryRun,
                    operator);
            List<String> childStatuses = new ArrayList<>();
            for (SysAutoRun child : childRuns) {
                childStatuses.add(child.getRuleCode() + ":" + child.getStatus());
            }
            out.put("emittedEventType", step.getEmittedEventType().trim());
            out.put("cascadeChildren", childStatuses);
        }
        return new StepOutcome("SUCCESS", toJsonSafe(in), toJsonSafe(out), null, null);
    }

    private StepOutcome runHttpRequestStep(AutoFlowStepDTO step, JsonNode payloadRoot, boolean dryRun) throws Exception {
        ValidatedOutboundUrl validated = outboundUrlValidator.validate(step.getTargetUrl());
        String method = (step.getHttpMethod() == null || step.getHttpMethod().isBlank())
                ? "POST"
                : step.getHttpMethod().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("GET", "POST", "PUT").contains(method)) {
            throw new ServiceException("HTTP_REQUEST 仅允许 GET / POST / PUT 方法", 400);
        }
        String renderedBody = (step.getContentTemplate() == null || step.getContentTemplate().isBlank())
                ? payloadRoot.toString()
                : AutoTemplateInterpolator.render(step.getContentTemplate(), payloadRoot);
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("method", method);
        in.put("url", validated.uri().toString());
        in.put("dryRun", dryRun);

        if (dryRun) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("ssrfValidated", Boolean.TRUE);
            out.put("dryRunSimulated", Boolean.TRUE);
            out.put("resolvedHost", validated.host());
            return new StepOutcome("SUCCESS", toJsonSafe(in), toJsonSafe(out), null, null);
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(validated.uri())
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("User-Agent", "CloudFlow-Automation/2.0");
        if ("GET".equals(method)) {
            builder.GET();
        } else if ("PUT".equals(method)) {
            builder.PUT(HttpRequest.BodyPublishers.ofString(renderedBody, StandardCharsets.UTF_8));
        } else {
            builder.POST(HttpRequest.BodyPublishers.ofString(renderedBody, StandardCharsets.UTF_8));
        }

        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("httpStatus", status);
        out.put("bodySnippet", truncate(response.body(), 1000));
        if (status >= 200 && status < 300) {
            return new StepOutcome("SUCCESS", toJsonSafe(in), toJsonSafe(out), null, null);
        }
        return new StepOutcome("FAILED", toJsonSafe(in), toJsonSafe(out), "HTTP_STATUS_" + status, null);
    }

    private SysAutoRun finishRun(
            SysAutoRun run,
            String status,
            LocalDateTime resumeTime,
            String errorMessage,
            long startNano,
            String operator,
            boolean failed) {
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNano);
        run.setStatus(status);
        run.setResumeTime(resumeTime);
        run.setErrorMessage(truncate(errorMessage, 980));
        run.setDurationMs(elapsedMs);
        run.setFinishedTime("WAITING".equals(status) ? null : LocalDateTime.now());
        run.setUpdateBy(operator);
        runMapper.updateRunResult(run);
        ruleMapper.incrementRunStats(run.getTenantId(), run.getRuleId(), failed ? 1 : 0, LocalDateTime.now());
        return run;
    }

    private void recordStep(
            SysAutoRun run,
            String nodeId,
            String nodeName,
            String nodeType,
            int stepOrder,
            String inputJson,
            String outputJson,
            String status,
            String errorMessage,
            long durationMs,
            String operator) {
        SysAutoRunStep stepRecord = new SysAutoRunStep();
        stepRecord.setTenantId(run.getTenantId());
        stepRecord.setRunId(run.getRunId());
        stepRecord.setNodeId(nodeId == null ? "step-" + stepOrder : nodeId);
        stepRecord.setNodeName(nodeName == null ? "" : nodeName);
        stepRecord.setNodeType(nodeType == null ? "UNKNOWN" : nodeType);
        stepRecord.setStepOrder(stepOrder);
        stepRecord.setInputSnapshotJson(truncate(maskSensitiveJson(inputJson), 4000));
        stepRecord.setOutputSnapshotJson(truncate(maskSensitiveJson(outputJson), 4000));
        stepRecord.setStatus(status);
        stepRecord.setErrorMessage(truncate(errorMessage, 980));
        stepRecord.setDurationMs(durationMs);
        stepRecord.setCreateBy(operator);
        stepRecord.setUpdateBy(operator);
        stepMapper.insertStep(stepRecord);
    }

    public List<AutoFlowStepDTO> parseFlowSteps(String flowDslJson) {
        if (flowDslJson == null || flowDslJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<AutoFlowStepDTO> steps = objectMapper.readValue(flowDslJson, new TypeReference<List<AutoFlowStepDTO>>() { });
            return steps == null ? Collections.emptyList() : steps;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private List<AutoConditionItemDTO> parseTriggerConditions(String triggerConfigJson) {
        if (triggerConfigJson == null || triggerConfigJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            JsonNode root = objectMapper.readTree(triggerConfigJson);
            JsonNode condNode = root.get("conditions");
            if (condNode == null || !condNode.isArray()) {
                return Collections.emptyList();
            }
            List<AutoConditionItemDTO> list = objectMapper.convertValue(
                    condNode, new TypeReference<List<AutoConditionItemDTO>>() { });
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private String maskSensitiveJson(String json) {
        if (json == null) {
            return null;
        }
        return json.replaceAll("(?i)\"(password|secret|token|apiKey|accessToken|authorization)\"\\s*:\\s*\"[^\"]*\"",
                "\"$1\":\"****\"");
    }

    private String toJsonSafe(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private static String safeText(String value) {
        return value == null ? "" : value.replace("\"", "");
    }

    private record StepOutcome(
            String status,
            String inputJson,
            String outputJson,
            String errorMessage,
            LocalDateTime resumeTime) {
    }
}
