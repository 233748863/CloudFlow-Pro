package com.cloudflow.oa.kb.enums;

import com.cloudflow.common.core.exception.ServiceException;

import java.util.Locale;

/**
 * 知识空间可见性模式。
 */
public enum KbVisibilityMode {
    PRIVATE(KbRoleLevel.NO_ACCESS),
    TENANT_READ(KbRoleLevel.VIEWER),
    TENANT_EDIT(KbRoleLevel.EDITOR);

    private final KbRoleLevel defaultRoleLevel;

    KbVisibilityMode(KbRoleLevel defaultRoleLevel) {
        this.defaultRoleLevel = defaultRoleLevel;
    }

    public KbRoleLevel getDefaultRoleLevel() {
        return defaultRoleLevel;
    }

    public static KbVisibilityMode fromCode(String code) {
        if (code == null || code.isBlank()) {
            return TENANT_READ;
        }
        try {
            return KbVisibilityMode.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ServiceException("不支持的空间可见模式: " + code, 400);
        }
    }
}
