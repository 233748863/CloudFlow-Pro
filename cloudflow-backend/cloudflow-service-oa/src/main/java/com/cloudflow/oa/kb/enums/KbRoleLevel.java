package com.cloudflow.oa.kb.enums;

import com.cloudflow.common.core.exception.ServiceException;

import java.util.Locale;

/**
 * 知识空间/页面权限等级，按从低到高排序：NO_ACCESS < VIEWER < COMMENTER < EDITOR < ADMIN。
 */
public enum KbRoleLevel {
    NO_ACCESS(0),
    VIEWER(1),
    COMMENTER(2),
    EDITOR(3),
    ADMIN(4);

    private final int rank;

    KbRoleLevel(int rank) {
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }

    public boolean atLeast(KbRoleLevel required) {
        if (required == null) {
            return true;
        }
        return this.rank >= required.rank;
    }

    public static KbRoleLevel higher(KbRoleLevel left, KbRoleLevel right) {
        if (left == null) {
            return right != null ? right : NO_ACCESS;
        }
        if (right == null) {
            return left;
        }
        return left.rank >= right.rank ? left : right;
    }

    public static KbRoleLevel fromCode(String code) {
        if (code == null || code.isBlank()) {
            return NO_ACCESS;
        }
        try {
            return KbRoleLevel.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ServiceException("不支持的知识权限等级: " + code, 400);
        }
    }
}
