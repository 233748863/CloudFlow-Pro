package com.cloudflow.auth.automation.engine;

/**
 * 自动化死循环级联深度（硬上限 5）与同链路规则重入熔断防线。
 */
public final class AutoLoopGuard {

    /** 跨模块级联触发硬上限：cascadeDepth 允许 0..5，超过 5 立即阻断并标记 LOOP_BLOCKED */
    public static final int MAX_CASCADE_DEPTH = 5;

    private AutoLoopGuard() {
    }

    /**
     * 校验当前规则是否允许在指定上下文中执行。
     * 1. cascadeDepth > 5 立即阻断；
     * 2. visitedRuleIds 已包含当前 ruleId 立即阻断（防止 A->B->A 或 A->A 无限重入）。
     */
    public static AutoLoopGuardDecision evaluate(Long ruleId, AutoExecutionContext context) {
        if (context == null) {
            return AutoLoopGuardDecision.allow();
        }
        if (context.getCascadeDepth() > MAX_CASCADE_DEPTH) {
            return AutoLoopGuardDecision.block(
                    "级联深度超出硬上限(" + MAX_CASCADE_DEPTH + ")，当前深度=" + context.getCascadeDepth()
                            + "，traceId=" + context.getTraceId());
        }
        if (ruleId != null && context.getVisitedRuleIds().contains(ruleId)) {
            return AutoLoopGuardDecision.block(
                    "检测到同链路规则重入循环，ruleId=" + ruleId + " 已在当前调用链执行过，traceId=" + context.getTraceId());
        }
        return AutoLoopGuardDecision.allow();
    }
}
