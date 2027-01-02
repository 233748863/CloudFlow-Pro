package com.cloudflow.workflow.domain.enums;

import java.util.Locale;

/**
 * 审批人/办理人来源策略枚举（全覆盖 11 种解析通道）。
 */
public enum ApproverSource {
    USER("指定单人"),
    USERS("指定多人"),
    ROLE("指定角色"),
    DEPT("指定部门成员"),
    DEPT_MANAGER("发起人部门主管"),
    FORM_DEPT_MANAGER("表单所选部门主管"),
    MULTI_LEVEL_MANAGER("连续多级主管"),
    INITIATOR("发起人本人"),
    INITIATOR_SELECTED("发起人自选"),
    VARIABLE_USER("表单人员字段"),
    FROZEN_FROM_CALLER("服务端冻结审批人");

    private final String label;

    ApproverSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ApproverSource parseOrDefault(String raw, ApproverSource fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("SPECIFIED_USERS".equals(upper) || "USER_LIST".equals(upper)) {
            return USERS;
        }
        if ("FORM_USER_FIELD".equals(upper)) {
            return VARIABLE_USER;
        }
        for (ApproverSource src : values()) {
            if (src.name().equals(upper)) {
                return src;
            }
        }
        return fallback;
    }
}
