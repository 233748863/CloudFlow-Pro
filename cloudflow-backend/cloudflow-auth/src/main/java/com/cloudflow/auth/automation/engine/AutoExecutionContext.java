package com.cloudflow.auth.automation.engine;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 自动化跨模块级联调用上下文（携带全链路 traceId、cascadeDepth 与已访问 ruleIds）。
 */
public class AutoExecutionContext {

    private final String traceId;
    private final int cascadeDepth;
    private final Set<Long> visitedRuleIds;

    public AutoExecutionContext(String traceId, int cascadeDepth, Set<Long> visitedRuleIds) {
        this.traceId = (traceId == null || traceId.isBlank())
                ? "at_" + UUID.randomUUID().toString().replace("-", "")
                : traceId.trim();
        this.cascadeDepth = Math.max(0, cascadeDepth);
        this.visitedRuleIds = visitedRuleIds == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(visitedRuleIds));
    }

    public static AutoExecutionContext root() {
        return new AutoExecutionContext(null, 0, Collections.emptySet());
    }

    public String getTraceId() {
        return traceId;
    }

    public int getCascadeDepth() {
        return cascadeDepth;
    }

    public Set<Long> getVisitedRuleIds() {
        return visitedRuleIds;
    }

    /**
     * 生成进入当前规则并派生下一级联事件时传递的子上下文（深度 + 1，记录当前 ruleId）。
     */
    public AutoExecutionContext nextCascade(Long currentRuleId) {
        Set<Long> nextVisited = new LinkedHashSet<>(visitedRuleIds);
        if (currentRuleId != null) {
            nextVisited.add(currentRuleId);
        }
        return new AutoExecutionContext(traceId, cascadeDepth + 1, nextVisited);
    }
}
