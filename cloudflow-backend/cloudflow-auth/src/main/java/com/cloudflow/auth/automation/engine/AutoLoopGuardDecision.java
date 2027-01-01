package com.cloudflow.auth.automation.engine;

/**
 * 自动化防循环熔断判定结果。
 */
public record AutoLoopGuardDecision(boolean allowed, String reason) {

    public static AutoLoopGuardDecision allow() {
        return new AutoLoopGuardDecision(true, null);
    }

    public static AutoLoopGuardDecision block(String reason) {
        return new AutoLoopGuardDecision(false, reason);
    }
}
