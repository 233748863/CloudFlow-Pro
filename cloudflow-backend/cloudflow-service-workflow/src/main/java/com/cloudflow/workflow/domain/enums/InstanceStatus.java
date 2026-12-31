package com.cloudflow.workflow.domain.enums;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import java.util.List;
import java.util.Locale;

/**
 * 流程实例 10 态标准状态枚举。
 */
public enum InstanceStatus {
    RUNNING("进行中", false),
    PAUSED("已挂起", false),
    PASSED("已通过", true),
    AUTO_PASSED("自动通过", true),
    REJECTED("已驳回", true),
    WITHDRAWN("已撤回", true),
    TERMINATED("已终止", true),
    INVALIDATED("已作废", true),
    CANCELLED("已取消", true),
    FAILED("执行异常", false);

    private final String label;
    private final boolean terminal;

    InstanceStatus(String label, boolean terminal) {
        this.label = label;
        this.terminal = terminal;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return terminal;
    }

    public boolean isActive() {
        return this == RUNNING || this == PAUSED || this == FAILED;
    }

    public boolean isApprovedOutcome() {
        return this == PASSED || this == AUTO_PASSED;
    }

    public boolean isClosedWithoutApproval() {
        return this == REJECTED || this == WITHDRAWN || this == TERMINATED
                || this == INVALIDATED || this == CANCELLED;
    }

    public String toCallbackResult() {
        return switch (this) {
            case PASSED -> WorkflowCallbackConstants.RESULT_APPROVED;
            case AUTO_PASSED -> WorkflowCallbackConstants.RESULT_AUTO_APPROVED;
            case REJECTED -> WorkflowCallbackConstants.RESULT_REJECTED;
            case WITHDRAWN -> WorkflowCallbackConstants.RESULT_WITHDRAWN;
            case TERMINATED -> WorkflowCallbackConstants.RESULT_TERMINATED;
            case INVALIDATED -> WorkflowCallbackConstants.RESULT_INVALIDATED;
            case CANCELLED -> WorkflowCallbackConstants.RESULT_CANCELLED;
            default -> null;
        };
    }

    public static List<String> activeCodes() {
        return List.of(RUNNING.name(), PAUSED.name(), FAILED.name());
    }

    public static List<String> terminalCodes() {
        return List.of(PASSED.name(), AUTO_PASSED.name(), REJECTED.name(),
                WITHDRAWN.name(), TERMINATED.name(), INVALIDATED.name(), CANCELLED.name());
    }

    public static InstanceStatus parse(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        if ("APPROVED".equals(normalized) || "COMPLETED".equals(normalized)) {
            return PASSED;
        }
        if ("REVOKED".equals(normalized)) {
            return WITHDRAWN;
        }
        if ("SUSPENDED".equals(normalized)) {
            return PAUSED;
        }
        for (InstanceStatus value : values()) {
            if (value.name().equals(normalized)) {
                return value;
            }
        }
        return null;
    }
}
