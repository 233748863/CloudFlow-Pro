package com.cloudflow.workflow.domain.enums;

import java.util.Locale;

/**
 * 全流程同人自动去重模式枚举。
 */
public enum DedupMode {
    NONE("不去重"),
    ADJACENT("仅相邻节点自动跳过"),
    KEEP_FIRST("全流程仅首次审批"),
    KEEP_LAST("全流程仅末次审批");

    private final String label;

    DedupMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static DedupMode parseOrDefault(String raw, DedupMode fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        for (DedupMode mode : values()) {
            if (mode.name().equals(upper)) {
                return mode;
            }
        }
        return fallback;
    }
}
