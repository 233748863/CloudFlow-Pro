package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.mapper.WfNodeExecutionMapper;
import com.cloudflow.workflow.service.sla.SlaClockCalculator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 定时等待节点执行器（支持相对工作日历延时、表单日期字段或绝对时间点，由 wfTimerNodeScan Job 到点唤醒）。
 */
@Component
@RequiredArgsConstructor
public class TimerNodeExecutor implements NodeExecutor {

    private final SlaClockCalculator slaClockCalculator;
    private final WfNodeExecutionMapper nodeExecutionMapper;
    private final ObjectMapper objectMapper;

    @Override
    public NodeType supportedType() {
        return NodeType.TIMER;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime fireAt = resolveFireAt(cfg, ctx, now);
        if (!fireAt.isAfter(now)) {
            return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
        }
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("targetFireAt", fireAt.toString());
        meta.put("timerMode", cfg.getTimerMode());
        try {
            execution.setMetaJson(objectMapper.writeValueAsString(meta));
            nodeExecutionMapper.updateById(execution);
        } catch (Exception ignored) {
        }
        return ExecutionOutcome.waitHere();
    }

    private LocalDateTime resolveFireAt(NodeConfig cfg, ExecutionContext ctx, LocalDateTime now) {
        String mode = cfg.getTimerMode() != null ? cfg.getTimerMode().trim() : "RELATIVE";
        if (("FIELD_DATE".equalsIgnoreCase(mode) || "DATE_FIELD".equalsIgnoreCase(mode))
                && cfg.getTargetDateField() != null) {
            Object raw = ctx.mergedVariables().get(cfg.getTargetDateField());
            LocalDateTime parsed = parseDateTime(raw);
            if (parsed != null) {
                return parsed;
            }
        }
        if ("ABSOLUTE".equalsIgnoreCase(mode) && cfg.getAbsoluteTime() != null) {
            LocalDateTime parsed = parseDateTime(cfg.getAbsoluteTime());
            if (parsed != null) {
                return parsed;
            }
        }
        if ("CRON".equalsIgnoreCase(mode) && cfg.getCronExpr() != null && !cfg.getCronExpr().isBlank()) {
            try {
                org.springframework.scheduling.support.CronExpression cron =
                        org.springframework.scheduling.support.CronExpression.parse(cfg.getCronExpr().trim());
                LocalDateTime next = cron.next(now);
                if (next != null) {
                    return next;
                }
            } catch (IllegalArgumentException ignored) {
                // 非法 Cron 退回默认延时处理
            }
        }
        int delayMinutes = cfg.getDelayMinutes() != null ? cfg.getDelayMinutes() : 0;
        if (delayMinutes <= 0) {
            return now;
        }
        return slaClockCalculator.calculateDueTime(
                now, delayMinutes, cfg.getTimerCalendarMode(), ctx.getInstance().getStartUserId());
    }

    private LocalDateTime parseDateTime(Object raw) {
        if (raw == null) {
            return null;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            if (text.length() == 10) {
                return LocalDate.parse(text).atStartOfDay();
            }
            return LocalDateTime.parse(text.replace(" ", "T"));
        } catch (Exception ignored) {
            return null;
        }
    }
}
