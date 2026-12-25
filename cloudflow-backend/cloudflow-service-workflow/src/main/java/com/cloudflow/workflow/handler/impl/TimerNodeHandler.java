package com.cloudflow.workflow.handler.impl;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.holiday.api.HolidayCalendarService;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.enums.WfProcessStatus;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.handler.INodeHandler;
import com.cloudflow.workflow.service.TimerSchedulerService;
import com.cloudflow.workflow.service.WorkflowProcessStateService;
import com.cloudflow.workflow.service.WorkflowVariableSubstitution;
import com.cloudflow.workflow.service.WorkflowWaitState;
import com.cloudflow.workflow.service.remote.RemoteHrApprovalService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 定时节点处理器。
 * 严格使用标准 timerType（DELAY / FIXED_TIME / CRON_ONCE）与 delayValue/delayUnit，
 * 物理移除 SCHEDULE/delayMinutes 旧兼容分支；解析失败严格抛错阻断，禁止静默秒过。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimerNodeHandler implements INodeHandler {
    private static final Set<String> ALLOWED_TIMER_TYPES = Set.of("DELAY", "FIXED_TIME", "CRON_ONCE");
    private static final Set<String> ALLOWED_TIMER_ACTIONS = Set.of("AUTO_PASS", "AUTO_REJECT", "NOTIFY_ONLY");
    private static final Set<String> ALLOWED_DELAY_UNITS = Set.of("MINUTE", "HOUR", "DAY", "WORKDAY");

    private final TimerSchedulerService timerScheduler;
    private final HolidayCalendarService calendarService;
    private final RemoteHrApprovalService hrService;
    private final WorkflowProcessStateService stateService;

    @Override
    public String getNodeType() {
        return "TIMER";
    }

    @Override
    public boolean handle(WfNodeConfig node, WfProcessInstance instance, Map<String, Object> variables) {
        if (shouldSkipTimer(variables)) {
            return true;
        }
        Map<String, Object> props = node.getProps();
        if (props == null || props.isEmpty()) {
            throw WorkflowException.validationError("定时节点 [" + node.getTitle() + "] 缺少定时配置属性");
        }
        long expireAt = calculateExpiry(props, instance, variables, LocalDateTime.now());
        if (expireAt <= System.currentTimeMillis()) {
            expireAt = System.currentTimeMillis();
        }
        String generation = UUID.randomUUID().toString();
        Map<String, Object> timerData = new HashMap<>();
        timerData.put("timerType", props.getOrDefault("timerType", "DELAY"));
        timerData.put("timerAction", props.getOrDefault("timerAction", "AUTO_PASS"));
        timerData.put("expireAt", expireAt);
        timerData.put("retryCount", 0);
        WorkflowWaitState.Pending pending = WorkflowWaitState.register(
                instance, variables, generation, "TIMER", node.getId(), timerData);
        stateService.transition(instance, WfProcessStatus.PENDING);
        timerScheduler.scheduleAfterCommit(instance, pending);
        log.info("定时节点等待中: instanceId={}, nodeKey={}, expireAt={}", instance.getInstanceId(), node.getId(), expireAt);
        return false;
    }

    public long calculateExpiry(Map<String, Object> props, WfProcessInstance instance,
                                Map<String, Object> variables, LocalDateTime now) {
        String timerType = String.valueOf(props.getOrDefault("timerType", "DELAY")).trim().toUpperCase();
        if (!ALLOWED_TIMER_TYPES.contains(timerType)) {
            throw WorkflowException.validationError("不支持的定时类型: " + timerType + "（仅支持 DELAY/FIXED_TIME/CRON_ONCE）");
        }
        if ("FIXED_TIME".equals(timerType)) {
            Object rawFixed = props.get("fixedTime");
            if (rawFixed == null || !StringUtils.hasText(String.valueOf(rawFixed))) {
                throw WorkflowException.validationError("固定时间定时节点必须配置 fixedTime");
            }
            String fixed = WorkflowVariableSubstitution.replace(String.valueOf(rawFixed), variables,
                    props.get("allowedVariables"));
            try {
                return epoch(parseTime(fixed));
            } catch (RuntimeException failure) {
                throw WorkflowException.validationError("固定时间格式应为 yyyy-MM-dd HH:mm:ss，实际值: " + fixed);
            }
        }
        if ("CRON_ONCE".equals(timerType)) {
            Object rawCron = props.get("cronExpression");
            if (rawCron == null || !StringUtils.hasText(String.valueOf(rawCron))) {
                throw WorkflowException.validationError("Cron 定时节点必须配置 cronExpression");
            }
            LocalDateTime next;
            try {
                next = CronExpression.parse(String.valueOf(rawCron)).next(now);
            } catch (IllegalArgumentException ex) {
                throw WorkflowException.validationError("定时 Cron 表达式无效: " + rawCron);
            }
            if (next == null) {
                throw WorkflowException.validationError("定时表达式没有下一次执行时间");
            }
            return epoch(next);
        }
        int amount = delayValue(props);
        String unit = String.valueOf(props.getOrDefault("delayUnit", "HOUR")).trim().toUpperCase();
        LocalDateTime target = switch (unit) {
            case "MINUTE" -> now.plusMinutes(amount);
            case "HOUR" -> now.plusHours(amount);
            case "DAY" -> now.plusDays(amount);
            case "WORKDAY" -> calendarService.nextWorkday(resolveCalendarId(props, instance, now), now.toLocalDate(), amount)
                    .atTime(now.toLocalTime());
            default -> throw WorkflowException.validationError("未知延迟单位: " + unit);
        };
        return epoch(target);
    }

    public static void validate(WfNodeConfig node) {
        if (!"TIMER".equals(node.getType())) {
            return;
        }
        Map<String, Object> props = node.getProps();
        if (props == null || props.isEmpty()) {
            throw WorkflowException.validationError("定时节点缺少配置属性");
        }
        String timerType = String.valueOf(props.getOrDefault("timerType", "DELAY")).trim().toUpperCase();
        if (!ALLOWED_TIMER_TYPES.contains(timerType)) {
            throw WorkflowException.validationError("未知定时类型: " + timerType);
        }
        String action = String.valueOf(props.getOrDefault("timerAction", "AUTO_PASS")).trim().toUpperCase();
        if (!ALLOWED_TIMER_ACTIONS.contains(action)) {
            throw WorkflowException.validationError("未知定时到期动作: " + action);
        }
        if ("DELAY".equals(timerType)) {
            delayValue(props);
            String unit = String.valueOf(props.getOrDefault("delayUnit", "HOUR")).trim().toUpperCase();
            if (!ALLOWED_DELAY_UNITS.contains(unit)) {
                throw WorkflowException.validationError("未知定时延迟单位: " + unit);
            }
        }
        if ("CRON_ONCE".equals(timerType) && !CronExpression.isValidExpression(String.valueOf(props.get("cronExpression")))) {
            throw WorkflowException.validationError("定时表达式无效");
        }
    }

    private Long resolveCalendarId(Map<String, Object> props, WfProcessInstance instance, LocalDateTime now) {
        if (props.get("calendarId") != null) {
            return new BigDecimal(String.valueOf(props.get("calendarId"))).longValueExact();
        }
        if (instance.getStartUserId() == null) {
            throw WorkflowException.validationError("工作日定时需要发起人的员工档案");
        }
        R<List<Map<String, Object>>> response = hrService.listJobLevels(instance.getTenantId(), List.of(instance.getStartUserId()));
        if (response == null || response.getCode() != 200 || response.getData() == null || response.getData().size() != 1) {
            throw WorkflowException.invalidState("无法查询发起人的员工日历归属");
        }
        Map<String, Object> employee = response.getData().get(0);
        Long tenantId = new BigDecimal(String.valueOf(employee.get("tenantId"))).longValueExact();
        Long userId = new BigDecimal(String.valueOf(employee.get("userId"))).longValueExact();
        if (!Objects.equals(instance.getTenantId(), tenantId) || !Objects.equals(instance.getStartUserId(), userId)) {
            throw WorkflowException.permissionDenied("员工日历归属租户或用户不匹配");
        }
        Long employeeId = new BigDecimal(String.valueOf(employee.get("employeeId"))).longValueExact();
        return calendarService.resolveCalendarId(employeeId, now.toLocalDate());
    }

    private static int delayValue(Map<String, Object> props) {
        try {
            Object raw = props.get("delayValue");
            if (raw == null) {
                throw WorkflowException.validationError("延迟定时节点必须配置 delayValue");
            }
            int amount = new BigDecimal(String.valueOf(raw)).intValueExact();
            if (amount > 0 && amount <= 36500) {
                return amount;
            }
        } catch (WorkflowException ex) {
            throw ex;
        } catch (RuntimeException ignored) {
        }
        throw WorkflowException.validationError("延迟值必须为 1 至 36500 之间的整数");
    }

    private static LocalDateTime parseTime(String value) {
        return LocalDateTime.parse(value, value.contains("T") ? DateTimeFormatter.ISO_LOCAL_DATE_TIME
                : DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private static long epoch(LocalDateTime time) {
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private boolean shouldSkipTimer(Map<String, Object> variables) {
        Object value = variables == null ? null : variables.get("_skipTimers");
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        return value instanceof String text && ("true".equalsIgnoreCase(text.trim()) || "1".equals(text.trim()));
    }
}
