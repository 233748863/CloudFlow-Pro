package com.cloudflow.workflow.domain.enums;

import java.util.Locale;

/**
 * 审批签核方式枚举。
 */
public enum SignMode {
    SINGLE("单人审批"),
    ANY("或签(一人通过即可)"),
    ALL("全员会签"),
    PERCENT("比例会签"),
    SEQUENTIAL("依次顺序签"),
    WEIGHT("权重票签");

    private final String label;

    SignMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isCountersignGroup() {
        return this != SINGLE;
    }

    public static SignMode parseOrDefault(String raw, SignMode fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("OR_SIGN".equals(upper)) {
            return ANY;
        }
        if ("AND_SIGN".equals(upper)) {
            return ALL;
        }
        for (SignMode mode : values()) {
            if (mode.name().equals(upper)) {
                return mode;
            }
        }
        return fallback;
    }
}
