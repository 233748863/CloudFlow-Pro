package com.cloudflow.workflow.engine.governance;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.DuplicateGuardConfig;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 流程防重与日期区间重叠拦截器（支撑 UNIQUE_FIELDS 与 DATE_RANGE_OVERLAP 两种模式）。
 */
@Component
@RequiredArgsConstructor
public class DuplicateGuardValidator {

    private final WfInstanceMapper instanceMapper;
    private final ObjectMapper objectMapper;

    public void validateBeforeStart(Long tenantId, Long startUserId, String processKey,
                                    DuplicateGuardConfig guard, Map<String, Object> formData) {
        if (guard == null || !Boolean.TRUE.equals(guard.getEnabled()) || formData == null) {
            return;
        }
        List<String> scopeStatuses = (guard.getScopeStatuses() == null || guard.getScopeStatuses().isEmpty())
                ? List.of("RUNNING", "PASSED", "AUTO_PASSED")
                : guard.getScopeStatuses();
        List<WfInstance> existing = instanceMapper.selectByStarterAndProcessKeyAndStatuses(
                tenantId, startUserId, processKey, scopeStatuses);
        if (existing == null || existing.isEmpty()) {
            return;
        }

        String conflictMsg = guard.getConflictMessage() != null && !guard.getConflictMessage().isBlank()
                ? guard.getConflictMessage()
                : "已存在冲突的同类申请，请勿重复提交";

        if ("DATE_RANGE_OVERLAP".equalsIgnoreCase(guard.getMode())) {
            DateSpan incoming = extractDateSpan(formData.get(guard.getDateRangeField()));
            if (incoming == null) {
                return;
            }
            for (WfInstance inst : existing) {
                Map<String, Object> prevData = readMap(inst.getFormDataJson());
                DateSpan prev = extractDateSpan(prevData.get(guard.getDateRangeField()));
                if (prev != null && incoming.overlaps(prev)) {
                    throw WorkflowException.duplicateGuard(conflictMsg + "（冲突单号：" + inst.getProcessNo() + "）");
                }
            }
            return;
        }

        if (guard.getUniqueFields() == null || guard.getUniqueFields().isEmpty()) {
            return;
        }
        for (WfInstance inst : existing) {
            Map<String, Object> prevData = readMap(inst.getFormDataJson());
            boolean allMatched = true;
            for (String field : guard.getUniqueFields()) {
                Object newVal = formData.get(field);
                Object oldVal = prevData.get(field);
                if (newVal == null || !Objects.equals(String.valueOf(newVal).trim(), String.valueOf(oldVal).trim())) {
                    allMatched = false;
                    break;
                }
            }
            if (allMatched) {
                throw WorkflowException.duplicateGuard(conflictMsg + "（冲突单号：" + inst.getProcessNo() + "）");
            }
        }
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

    private DateSpan extractDateSpan(Object raw) {
        if (raw == null) {
            return null;
        }
        Object startObj = null;
        Object endObj = null;
        if (raw instanceof Map<?, ?> map) {
            startObj = map.containsKey("start") ? map.get("start") : map.get("startTime");
            endObj = map.containsKey("end") ? map.get("end") : map.get("endTime");
        } else if (raw instanceof List<?> list && list.size() >= 2) {
            startObj = list.get(0);
            endObj = list.get(1);
        }
        LocalDateTime start = parseDateTime(startObj, false);
        LocalDateTime end = parseDateTime(endObj, true);
        if (start == null || end == null || end.isBefore(start)) {
            return null;
        }
        return new DateSpan(start, end);
    }

    private LocalDateTime parseDateTime(Object obj, boolean endOfDay) {
        if (obj == null) {
            return null;
        }
        String text = String.valueOf(obj).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            if (text.length() == 10) {
                LocalDate date = LocalDate.parse(text);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            return LocalDateTime.parse(text.replace(" ", "T"));
        } catch (Exception ignored) {
            return null;
        }
    }

    private record DateSpan(LocalDateTime start, LocalDateTime end) {
        boolean overlaps(DateSpan other) {
            return !this.end.isBefore(other.start) && !other.end.isBefore(this.start);
        }
    }
}
