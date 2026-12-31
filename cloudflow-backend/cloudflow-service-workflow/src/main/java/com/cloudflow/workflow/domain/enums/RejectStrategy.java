package com.cloudflow.workflow.domain.enums;

import java.util.Locale;

/**
 * 审批驳回/退回 5 种标准策略。
 */
public enum RejectStrategy {
    TO_INITIATOR("退回发起人重提"),
    TO_PREVIOUS_NODE("退回上一节点"),
    TO_SPECIFIED_NODE("退回指定历史节点"),
    RETURN_TO_CURRENT("驳回重审直返当前节点"),
    TERMINATE("驳回直接终止流程");

    private final String label;

    RejectStrategy(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static RejectStrategy parseOrDefault(String raw, RejectStrategy fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        for (RejectStrategy value : values()) {
            if (value.name().equals(upper)) {
                return value;
            }
        }
        return fallback;
    }
}
