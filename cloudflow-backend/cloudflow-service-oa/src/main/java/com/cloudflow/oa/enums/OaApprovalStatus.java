package com.cloudflow.oa.enums;

import java.util.Set;

/**
 * OA 业务单据统一审批状态枚举。
 */
public enum OaApprovalStatus {

    DRAFT("草稿"),
    APPROVING("审批中"),
    APPROVED("已通过"),
    REJECTED("已驳回"),
    CANCELLED("已取消");

    private static final Set<String> EDITABLE_CODES = Set.of(DRAFT.name(), REJECTED.name());
    private static final Set<String> CANCELLABLE_CODES = Set.of(DRAFT.name(), APPROVING.name(), REJECTED.name());

    private final String label;

    OaApprovalStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static boolean isEditable(String status) {
        return status != null && EDITABLE_CODES.contains(status);
    }

    public static boolean isCancellable(String status) {
        return status != null && CANCELLABLE_CODES.contains(status);
    }
}
