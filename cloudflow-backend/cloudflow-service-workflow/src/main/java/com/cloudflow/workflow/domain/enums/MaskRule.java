package com.cloudflow.workflow.domain.enums;

import java.util.Locale;

/**
 * 表单字段服务端脱敏规则枚举。
 */
public enum MaskRule {
    NONE,
    PHONE,
    ID_CARD,
    BANK_CARD,
    AMOUNT;

    public static MaskRule parseOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return NONE;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        for (MaskRule rule : values()) {
            if (rule.name().equals(upper)) {
                return rule;
            }
        }
        return NONE;
    }

    public String apply(Object rawValue) {
        if (rawValue == null) {
            return null;
        }
        String text = String.valueOf(rawValue);
        if (text.isEmpty() || this == NONE) {
            return text;
        }
        return switch (this) {
            case PHONE -> text.length() >= 7
                    ? text.substring(0, 3) + "****" + text.substring(text.length() - 4)
                    : "***";
            case ID_CARD -> text.length() >= 10
                    ? text.substring(0, 6) + "********" + text.substring(text.length() - 4)
                    : "****";
            case BANK_CARD -> text.length() >= 8
                    ? text.substring(0, 4) + " **** **** " + text.substring(text.length() - 4)
                    : "****";
            case AMOUNT -> "¥***.**";
            default -> text;
        };
    }
}
