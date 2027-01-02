package com.cloudflow.auth.automation.service;

import com.cloudflow.auth.automation.dto.AutoConditionItemDTO;
import com.cloudflow.auth.automation.dto.AutoFlowStepDTO;
import com.cloudflow.auth.automation.dto.AutoRuleSaveDTO;
import com.cloudflow.auth.automation.dto.AutoRuleStatusDTO;
import com.cloudflow.auth.automation.dto.AutoRuleTestRunDTO;
import com.cloudflow.auth.automation.engine.AutoConditionEvaluator;
import com.cloudflow.auth.automation.engine.AutoExecutionContext;
import com.cloudflow.auth.automation.engine.AutoExecutionEngine;
import com.cloudflow.auth.automation.entity.SysAutoRule;
import com.cloudflow.auth.automation.entity.SysAutoRun;
import com.cloudflow.auth.automation.entity.SysAutoRunStep;
import com.cloudflow.auth.automation.entity.SysDomainEventCatalog;
import com.cloudflow.auth.automation.mapper.SysAutoRuleMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunStepMapper;
import com.cloudflow.auth.automation.mapper.SysDomainEventCatalogMapper;
import com.cloudflow.auth.automation.vo.AutoInboundAcceptVO;
import com.cloudflow.auth.automation.vo.AutoRuleCreateVO;
import com.cloudflow.auth.automation.vo.AutoRuleVO;
import com.cloudflow.auth.automation.vo.AutoRunDetailVO;
import com.cloudflow.auth.automation.vo.AutoRunStepVO;
import com.cloudflow.auth.automation.vo.AutoRunVO;
import com.cloudflow.auth.automation.vo.DomainEventCatalogVO;
import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.cloudflow.auth.webhook.security.WebhookSecretHelper;
import com.cloudflow.auth.webhook.security.WebhookSignatureUtil;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 跨模块无代码事件自动化规则管理、试跑测试、入站触发与运行轨迹服务。
 */
@Service
@RequiredArgsConstructor
public class AutomationRuleService {

    private static final Set<String> ALLOWED_TRIGGER_TYPES = Set.of(
            "DOMAIN_EVENT", "SCHEDULE_CRON", "INBOUND_WEBHOOK"
    );
    private static final Set<String> ALLOWED_RULE_STATUS = Set.of(
            "DRAFT", "ACTIVE", "PAUSED"
    );

    private final SysDomainEventCatalogMapper catalogMapper;
    private final SysAutoRuleMapper ruleMapper;
    private final SysAutoRunMapper runMapper;
    private final SysAutoRunStepMapper stepMapper;
    private final AutoExecutionEngine executionEngine;
    private final SafeOutboundUrlValidator outboundUrlValidator;
    private final WebhookSecretHelper secretHelper;
    private final ObjectMapper objectMapper;

    public List<DomainEventCatalogVO> listEventCatalog(String module, Boolean automationOnly, Boolean webhookOnly) {
        List<SysDomainEventCatalog> rows = catalogMapper.selectActiveCatalog(module, automationOnly, webhookOnly);
        List<DomainEventCatalogVO> result = new ArrayList<>();
        if (rows != null) {
            for (SysDomainEventCatalog row : rows) {
                result.add(toCatalogVO(row));
            }
        }
        return result;
    }

    public List<AutoRuleVO> listRules(String keyword, String triggerType, String status) {
        Long tenantId = requireTenantId();
        List<SysAutoRule> rows = ruleMapper.selectByTenant(tenantId, keyword, triggerType, status);
        List<AutoRuleVO> result = new ArrayList<>();
        if (rows != null) {
            for (SysAutoRule row : rows) {
                result.add(toRuleVO(row));
            }
        }
        return result;
    }

    public AutoRuleVO getRule(Long ruleId) {
        return toRuleVO(requireRule(ruleId));
    }

    @Transactional(rollbackFor = Exception.class)
    public AutoRuleCreateVO createRule(AutoRuleSaveDTO dto) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        String ruleCode = dto.getRuleCode().trim();
        if (ruleMapper.selectByCode(tenantId, ruleCode) != null) {
            throw new ServiceException("规则编码已存在: " + ruleCode, 409);
        }
        validateRuleDefinition(dto);

        String plainInboundSecret = null;
        String inboundSecretCipher = null;
        if ("INBOUND_WEBHOOK".equalsIgnoreCase(dto.getTriggerType())) {
            plainInboundSecret = WebhookSignatureUtil.generateSecret();
            inboundSecretCipher = secretHelper.encrypt(plainInboundSecret);
        }

        SysAutoRule entity = new SysAutoRule();
        entity.setTenantId(tenantId);
        entity.setRuleCode(ruleCode);
        entity.setRuleName(dto.getRuleName().trim());
        entity.setDescription(dto.getDescription() == null ? "" : dto.getDescription().trim());
        entity.setTriggerType(dto.getTriggerType().trim().toUpperCase(Locale.ROOT));
        entity.setTriggerEventType(dto.getTriggerEventType() == null ? null : dto.getTriggerEventType().trim());
        entity.setTriggerConfigJson(buildTriggerConfigJson(dto));
        entity.setInboundSecretCipher(inboundSecretCipher);
        entity.setFlowDslJson(toJson(dto.getSteps()));
        entity.setMaxRunsPerMinute(dto.getMaxRunsPerMinute() == null ? 60 : dto.getMaxRunsPerMinute());
        entity.setStatus("DRAFT");
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        ruleMapper.insertRule(entity);

        SysAutoRule saved = ruleMapper.selectById(tenantId, entity.getRuleId());
        AutoRuleCreateVO vo = new AutoRuleCreateVO();
        vo.setRule(toRuleVO(saved == null ? entity : saved));
        vo.setPlainInboundSecret(plainInboundSecret);
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public AutoRuleVO updateRule(Long ruleId, AutoRuleSaveDTO dto) {
        SysAutoRule existing = requireRule(ruleId);
        validateRuleDefinition(dto);

        existing.setRuleName(dto.getRuleName().trim());
        existing.setDescription(dto.getDescription() == null ? "" : dto.getDescription().trim());
        existing.setTriggerType(dto.getTriggerType().trim().toUpperCase(Locale.ROOT));
        existing.setTriggerEventType(dto.getTriggerEventType() == null ? null : dto.getTriggerEventType().trim());
        existing.setTriggerConfigJson(buildTriggerConfigJson(dto));
        existing.setFlowDslJson(toJson(dto.getSteps()));
        existing.setMaxRunsPerMinute(dto.getMaxRunsPerMinute() == null ? 60 : dto.getMaxRunsPerMinute());
        existing.setVersion(dto.getVersion());
        existing.setUpdateBy(currentOperator());

        int updated = ruleMapper.updateRule(existing);
        if (updated <= 0) {
            throw new ServiceException("自动化规则已被他人更新，请刷新后重试", 409);
        }
        return toRuleVO(requireRule(ruleId));
    }

    @Transactional(rollbackFor = Exception.class)
    public AutoRuleVO updateRuleStatus(Long ruleId, AutoRuleStatusDTO dto) {
        SysAutoRule existing = requireRule(ruleId);
        String targetStatus = dto.getStatus() == null ? "" : dto.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_RULE_STATUS.contains(targetStatus)) {
            throw new ServiceException("规则状态仅支持 DRAFT / ACTIVE / PAUSED", 400);
        }
        int updated = ruleMapper.updateStatus(
                existing.getTenantId(),
                ruleId,
                targetStatus,
                dto.getVersion(),
                currentOperator());
        if (updated <= 0) {
            throw new ServiceException("规则状态更新冲突，请刷新后重试", 409);
        }
        return toRuleVO(requireRule(ruleId));
    }

    @Audit(name = "删除无代码自动化规则", spel = "#ruleId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long ruleId) {
        SysAutoRule existing = requireRule(ruleId);
        int affected = ruleMapper.softDelete(existing.getTenantId(), ruleId, currentOperator());
        if (affected <= 0) {
            throw new ServiceException("删除自动化规则失败", 500);
        }
    }

    public AutoRunDetailVO testRunRule(Long ruleId, AutoRuleTestRunDTO dto) {
        SysAutoRule rule = requireRule(ruleId);
        String payloadJson = (dto == null || dto.getPayloadJson() == null || dto.getPayloadJson().isBlank())
                ? "{}"
                : dto.getPayloadJson().trim();
        int depth = (dto == null || dto.getCascadeDepth() == null) ? 0 : dto.getCascadeDepth();
        Set<Long> visited = new LinkedHashSet<>();
        if (dto != null && dto.getVisitedRuleIds() != null) {
            visited.addAll(dto.getVisitedRuleIds());
        }
        AutoExecutionContext ctx = new AutoExecutionContext(dto == null ? null : dto.getTraceId(), depth, visited);
        SysAutoRun run = executionEngine.executeRule(rule, "test_" + Instant.now().toEpochMilli(), payloadJson, ctx, 0, true, currentOperator());
        return buildRunDetail(run);
    }

    /**
     * 公开入站 Webhook 端点：校验 HMAC-SHA256 签名并触发对应规则。
     */
    public AutoInboundAcceptVO handleInboundWebhook(
            String ruleCode,
            String webhookId,
            String timestampHeader,
            String signatureHeader,
            String rawBody) {
        if (ruleCode == null || ruleCode.isBlank()) {
            throw new ServiceException("入站规则编码不能为空", 400);
        }
        SysAutoRule rule = ruleMapper.selectActiveInboundByCode(ruleCode.trim());
        if (rule == null) {
            throw new ServiceException("入站自动化规则不存在或未启用", 404);
        }
        if (rule.getInboundSecretCipher() == null || rule.getInboundSecretCipher().isBlank()) {
            throw new ServiceException("该入站规则未初始化签名密钥", 500);
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader == null ? "" : timestampHeader.trim());
        } catch (NumberFormatException ex) {
            throw new ServiceException("缺少或非法的 webhook-timestamp 请求头", 401);
        }
        String secret = secretHelper.decrypt(rule.getInboundSecretCipher());
        String effectiveWebhookId = (webhookId == null || webhookId.isBlank()) ? "" : webhookId.trim();
        boolean verified = WebhookSignatureUtil.verifySignature(
                secret,
                effectiveWebhookId,
                timestamp,
                rawBody == null ? "" : rawBody,
                signatureHeader,
                Instant.now().getEpochSecond(),
                WebhookSignatureUtil.DEFAULT_TOLERANCE_SECONDS);
        if (!verified) {
            throw new ServiceException("入站 Webhook HMAC-SHA256 验签失败或时间戳已过期", 401);
        }
        SysAutoRun run = executionEngine.executeRule(
                rule,
                effectiveWebhookId,
                rawBody,
                AutoExecutionContext.root(),
                0,
                false,
                "inbound-webhook");

        AutoInboundAcceptVO vo = new AutoInboundAcceptVO();
        vo.setAccepted(!"LOOP_BLOCKED".equals(run.getStatus()));
        vo.setRunId(run.getRunId());
        vo.setTraceId(run.getTraceId());
        vo.setStatus(run.getStatus());
        vo.setMessage(run.getErrorMessage() == null ? "入站事件已受理并执行" : run.getErrorMessage());
        return vo;
    }

    public PageResult<AutoRunVO> listRuns(Long ruleId, String status, String traceId, PageQuery pageQuery) {
        Long tenantId = requireTenantId();
        int pageNum = (pageQuery == null || pageQuery.getPageNum() == null || pageQuery.getPageNum() < 1)
                ? 1 : pageQuery.getPageNum();
        int pageSize = (pageQuery == null || pageQuery.getPageSize() == null || pageQuery.getPageSize() < 1)
                ? 20 : Math.min(pageQuery.getPageSize(), 100);
        int offset = (pageNum - 1) * pageSize;

        long total = runMapper.countPage(tenantId, ruleId, status, traceId);
        if (total <= 0L) {
            return PageResult.empty(pageNum, pageSize);
        }
        List<SysAutoRun> rows = runMapper.selectPage(tenantId, ruleId, status, traceId, offset, pageSize);
        List<AutoRunVO> items = new ArrayList<>();
        for (SysAutoRun row : rows) {
            items.add(toRunVO(row));
        }
        return PageResult.of(items, total, pageNum, pageSize);
    }

    public AutoRunDetailVO getRunDetail(Long runId) {
        Long tenantId = requireTenantId();
        SysAutoRun run = runMapper.selectById(tenantId, runId);
        if (run == null) {
            throw new ServiceException("自动化运行轨迹不存在", 404);
        }
        return buildRunDetail(run);
    }

    /**
     * 失败步骤断点重跑：定位原运行中首个 FAILED 节点，跳过前置已成功步骤并从失败断点重新执行。
     */
    public AutoRunDetailVO replayFailedRun(Long runId) {
        Long tenantId = requireTenantId();
        SysAutoRun originRun = runMapper.selectById(tenantId, runId);
        if (originRun == null) {
            throw new ServiceException("原始自动化运行记录不存在", 404);
        }
        SysAutoRule rule = ruleMapper.selectById(tenantId, originRun.getRuleId());
        if (rule == null) {
            throw new ServiceException("关联自动化规则已被删除，无法断点重跑", 404);
        }
        List<SysAutoRunStep> originSteps = stepMapper.selectByRunId(tenantId, runId);
        int failedIndex = 0;
        if (originSteps != null) {
            for (SysAutoRunStep step : originSteps) {
                if ("FAILED".equals(step.getStatus()) && step.getStepOrder() != null && step.getStepOrder() > 0) {
                    failedIndex = step.getStepOrder() - 1;
                    break;
                }
            }
        }
        AutoExecutionContext replayCtx = new AutoExecutionContext(originRun.getTraceId(), 0, Collections.emptySet());
        SysAutoRun replayedRun = executionEngine.executeRule(
                rule,
                originRun.getTriggerEventId(),
                originRun.getTriggerPayloadJson(),
                replayCtx,
                failedIndex,
                false,
                currentOperator());
        return buildRunDetail(replayedRun);
    }

    /**
     * 定时唤醒处于 DELAY 等待态的自动化实例（先原子认领原 WAITING 实例，避免每 15 秒无限重复触发）。
     */
    @Scheduled(fixedDelay = 15000L)
    public void resumeWaitingRuns() {
        try {
            List<SysAutoRun> waiting = runMapper.selectWaitingToResume(LocalDateTime.now(), 20);
            if (waiting == null || waiting.isEmpty()) {
                return;
            }
            for (SysAutoRun run : waiting) {
                int claimed = runMapper.claimWaitingRun(run.getTenantId(), run.getRunId(), "delay-resumer");
                if (claimed != 1) {
                    continue;
                }
                SysAutoRule rule = ruleMapper.selectById(run.getTenantId(), run.getRuleId());
                if (rule == null) {
                    continue;
                }
                List<SysAutoRunStep> doneSteps = stepMapper.selectByRunId(run.getTenantId(), run.getRunId());
                int nextStepIndex = resolveNextStepIndexAfterDelay(doneSteps);
                AutoExecutionContext ctx = new AutoExecutionContext(
                        run.getTraceId(),
                        run.getCascadeDepth() == null ? 0 : run.getCascadeDepth(),
                        Collections.emptySet());
                executionEngine.executeRule(
                        rule,
                        run.getTriggerEventId(),
                        run.getTriggerPayloadJson(),
                        ctx,
                        nextStepIndex,
                        false,
                        "delay-resumer");
            }
        } catch (RuntimeException ex) {
            // 等待调度轮询异常仅忽略，防止中断调度线程
        }
    }

    /**
     * 定时扫描并触发 ACTIVE 状态的 SCHEDULE_CRON 自动化规则。
     */
    @Scheduled(fixedDelay = 60000L)
    public void pollScheduledRules() {
        try {
            List<SysAutoRule> rules = ruleMapper.selectActiveScheduledRules();
            if (rules == null || rules.isEmpty()) {
                return;
            }
            LocalDateTime now = LocalDateTime.now();
            for (SysAutoRule rule : rules) {
                String rawCron = extractCron(rule.getTriggerConfigJson());
                CronExpression cron = parseCronSafe(rawCron);
                if (cron == null) {
                    continue;
                }
                LocalDateTime baseline = rule.getLastRunTime() != null
                        ? rule.getLastRunTime()
                        : (rule.getUpdateTime() != null ? rule.getUpdateTime() : now.minusMinutes(2));
                LocalDateTime nextDue = cron.next(baseline);
                if (nextDue != null && !nextDue.isAfter(now)) {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("scheduledAt", now.toString());
                    payload.put("cronExpression", rawCron);
                    payload.put("ruleCode", rule.getRuleCode());
                    String eventId = "cron_" + rule.getRuleId() + "_" + (now.toEpochSecond(ZoneOffset.UTC) / 60L);
                    executionEngine.executeRule(
                            rule,
                            eventId,
                            toJson(payload),
                            AutoExecutionContext.root(),
                            0,
                            false,
                            "cron-scheduler");
                }
            }
        } catch (RuntimeException ex) {
            // 定时规则扫描异常忽略，防止中断调度线程
        }
    }

    static int resolveNextStepIndexAfterDelay(List<SysAutoRunStep> doneSteps) {
        if (doneSteps == null || doneSteps.isEmpty()) {
            return 0;
        }
        int maxOrder = 0;
        for (SysAutoRunStep step : doneSteps) {
            if (step != null && step.getStepOrder() != null && step.getStepOrder() > maxOrder) {
                maxOrder = step.getStepOrder();
            }
        }
        return maxOrder;
    }

    static CronExpression parseCronSafe(String rawCron) {
        if (rawCron == null || rawCron.isBlank()) {
            return null;
        }
        String trimmed = rawCron.trim();
        String[] parts = trimmed.split("\\s+");
        String normalized = parts.length == 5 ? ("0 " + trimmed) : trimmed;
        try {
            return CronExpression.parse(normalized);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void validateRuleDefinition(AutoRuleSaveDTO dto) {
        String triggerType = dto.getTriggerType() == null ? "" : dto.getTriggerType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_TRIGGER_TYPES.contains(triggerType)) {
            throw new ServiceException("不支持的触发器类型: " + dto.getTriggerType(), 400);
        }
        if ("DOMAIN_EVENT".equals(triggerType)) {
            if (dto.getTriggerEventType() == null || dto.getTriggerEventType().isBlank()) {
                throw new ServiceException("领域事件触发器必须选择订阅事件", 400);
            }
            SysDomainEventCatalog catalog = catalogMapper.selectByEventType(dto.getTriggerEventType().trim());
            if (catalog == null || !Integer.valueOf(1).equals(catalog.getAllowAutomationFlag())) {
                throw new ServiceException("所选领域事件不存在或不允许自动化订阅: " + dto.getTriggerEventType(), 400);
            }
        }
        if ("SCHEDULE_CRON".equals(triggerType)) {
            if (dto.getCronExpression() == null || dto.getCronExpression().isBlank()
                    || parseCronSafe(dto.getCronExpression()) == null) {
                throw new ServiceException("定时触发器必须填写合法 Cron 表达式（支持 5 位或 6 位）", 400);
            }
        }
        AutoConditionEvaluator.validateConditions(dto.getTriggerConditions());

        List<AutoFlowStepDTO> steps = dto.getSteps();
        if (steps == null || steps.isEmpty() || steps.size() > 30) {
            throw new ServiceException("自动化编排步骤数量须在 1 到 30 之间", 400);
        }
        for (AutoFlowStepDTO step : steps) {
            String nodeType = step.getNodeType() == null ? "" : step.getNodeType().trim().toUpperCase(Locale.ROOT);
            if (!AutoExecutionEngine.ALLOWED_NODE_TYPES.contains(nodeType)) {
                throw new ServiceException("不支持的步骤节点类型: " + step.getNodeType(), 400);
            }
            if ("CONDITION_BRANCH".equals(nodeType)) {
                AutoConditionEvaluator.validateConditions(step.getConditions());
            } else if ("HTTP_REQUEST".equals(nodeType)) {
                outboundUrlValidator.validate(step.getTargetUrl());
            } else if ("UPDATE_ENTITY_FIELD".equals(nodeType)) {
                String field = step.getEntityField() == null ? "" : step.getEntityField().trim().toLowerCase(Locale.ROOT);
                if (!AutoExecutionEngine.ALLOWED_SAFE_ENTITY_FIELDS.contains(field)) {
                    throw new ServiceException("UPDATE_ENTITY_FIELD 仅允许修改白名单安全字段: "
                            + String.join(", ", AutoExecutionEngine.ALLOWED_SAFE_ENTITY_FIELDS), 400);
                }
            }
        }
    }

    private String buildTriggerConfigJson(AutoRuleSaveDTO dto) {
        Map<String, Object> config = new LinkedHashMap<>();
        if (dto.getCronExpression() != null && !dto.getCronExpression().isBlank()) {
            config.put("cronExpression", dto.getCronExpression().trim());
        }
        if (dto.getTriggerConditions() != null && !dto.getTriggerConditions().isEmpty()) {
            config.put("conditions", dto.getTriggerConditions());
        }
        return toJson(config);
    }

    private AutoRunDetailVO buildRunDetail(SysAutoRun run) {
        List<SysAutoRunStep> stepEntities = stepMapper.selectByRunId(run.getTenantId(), run.getRunId());
        List<AutoRunStepVO> stepVOs = new ArrayList<>();
        if (stepEntities != null) {
            for (SysAutoRunStep s : stepEntities) {
                stepVOs.add(toStepVO(s));
            }
        }
        AutoRunDetailVO detail = new AutoRunDetailVO();
        detail.setRun(toRunVO(run));
        detail.setSteps(stepVOs);
        return detail;
    }

    private DomainEventCatalogVO toCatalogVO(SysDomainEventCatalog entity) {
        DomainEventCatalogVO vo = new DomainEventCatalogVO();
        vo.setEventType(entity.getEventType());
        vo.setModule(entity.getModule());
        vo.setEventName(entity.getEventName());
        vo.setDescription(entity.getDescription());
        vo.setFields(parsePayloadFields(entity.getPayloadSchemaJson()));
        vo.setAllowAutomation(Integer.valueOf(1).equals(entity.getAllowAutomationFlag()));
        vo.setAllowWebhook(Integer.valueOf(1).equals(entity.getAllowWebhookFlag()));
        vo.setStatus(entity.getStatus());
        return vo;
    }

    private AutoRuleVO toRuleVO(SysAutoRule entity) {
        AutoRuleVO vo = new AutoRuleVO();
        vo.setRuleId(entity.getRuleId());
        vo.setRuleCode(entity.getRuleCode());
        vo.setRuleName(entity.getRuleName());
        vo.setDescription(entity.getDescription());
        vo.setTriggerType(entity.getTriggerType());
        vo.setTriggerEventType(entity.getTriggerEventType());
        vo.setCronExpression(extractCron(entity.getTriggerConfigJson()));
        vo.setTriggerConditions(extractTriggerConditions(entity.getTriggerConfigJson()));
        if ("INBOUND_WEBHOOK".equalsIgnoreCase(entity.getTriggerType())) {
            vo.setInboundUrl("/auth/public/automation/inbound/" + entity.getRuleCode());
            vo.setInboundSecretMasked(secretHelper.maskFromCipher(entity.getInboundSecretCipher()));
        }
        vo.setSteps(executionEngine.parseFlowSteps(entity.getFlowDslJson()));
        vo.setMaxRunsPerMinute(entity.getMaxRunsPerMinute());
        vo.setStatus(entity.getStatus());
        vo.setRunCount(entity.getRunCount());
        vo.setFailCount(entity.getFailCount());
        vo.setLastRunTime(entity.getLastRunTime());
        vo.setVersion(entity.getVersion());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private AutoRunVO toRunVO(SysAutoRun entity) {
        AutoRunVO vo = new AutoRunVO();
        vo.setRunId(entity.getRunId());
        vo.setRuleId(entity.getRuleId());
        vo.setRuleCode(entity.getRuleCode());
        vo.setRuleName(entity.getRuleName());
        vo.setTraceId(entity.getTraceId());
        vo.setCascadeDepth(entity.getCascadeDepth());
        vo.setTriggerEventId(entity.getTriggerEventId());
        vo.setTriggerEventType(entity.getTriggerEventType());
        vo.setTriggerPayloadJson(entity.getTriggerPayloadJson());
        vo.setStatus(entity.getStatus());
        vo.setResumeTime(entity.getResumeTime());
        vo.setErrorMessage(entity.getErrorMessage());
        vo.setDurationMs(entity.getDurationMs());
        vo.setStartedTime(entity.getStartedTime());
        vo.setFinishedTime(entity.getFinishedTime());
        return vo;
    }

    private AutoRunStepVO toStepVO(SysAutoRunStep entity) {
        AutoRunStepVO vo = new AutoRunStepVO();
        vo.setStepRunId(entity.getStepRunId());
        vo.setRunId(entity.getRunId());
        vo.setNodeId(entity.getNodeId());
        vo.setNodeName(entity.getNodeName());
        vo.setNodeType(entity.getNodeType());
        vo.setStepOrder(entity.getStepOrder());
        vo.setInputSnapshotJson(entity.getInputSnapshotJson());
        vo.setOutputSnapshotJson(entity.getOutputSnapshotJson());
        vo.setStatus(entity.getStatus());
        vo.setErrorMessage(entity.getErrorMessage());
        vo.setDurationMs(entity.getDurationMs());
        return vo;
    }

    private List<String> parsePayloadFields(String schemaJson) {
        if (schemaJson == null || schemaJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            JsonNode root = objectMapper.readTree(schemaJson);
            JsonNode fieldsNode = root.get("fields");
            if (fieldsNode == null || !fieldsNode.isArray()) {
                return Collections.emptyList();
            }
            List<String> fields = new ArrayList<>();
            for (JsonNode item : fieldsNode) {
                if (item != null && item.isTextual()) {
                    fields.add(item.asText());
                }
            }
            return fields;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private String extractCron(String triggerConfigJson) {
        if (triggerConfigJson == null || triggerConfigJson.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(triggerConfigJson);
            JsonNode node = root.get("cronExpression");
            return node != null && node.isTextual() ? node.asText() : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private List<AutoConditionItemDTO> extractTriggerConditions(String triggerConfigJson) {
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

    private SysAutoRule requireRule(Long ruleId) {
        Long tenantId = requireTenantId();
        SysAutoRule rule = ruleMapper.selectById(tenantId, ruleId);
        if (rule == null) {
            throw new ServiceException("自动化规则不存在", 404);
        }
        return rule;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ServiceException("自动化规则配置序列化失败", 500, ex);
        }
    }

    private Long requireTenantId() {
        Long tenantId = SecurityUtils.getTenantId();
        if (tenantId == null || tenantId <= 0L) {
            throw new ServiceException("缺少有效租户上下文", 401);
        }
        return tenantId;
    }

    private String currentOperator() {
        String username = SecurityUtils.getUsername();
        return (username == null || username.isBlank()) ? "system" : username;
    }
}
