package com.cloudflow.workflow.domain.enums;

import java.util.Locale;

/**
 * 13 类正交工作流节点类型枚举。
 */
public enum NodeType {
    START("发起节点"),
    APPROVAL("审批节点"),
    HANDLING("经办办理节点"),
    CC("抄送节点"),
    EXCLUSIVE_GATEWAY("排他条件网关"),
    PARALLEL_GATEWAY("并行网关"),
    INCLUSIVE_GATEWAY("包容网关"),
    TIMER("定时等待节点"),
    HTTP_TRIGGER("HTTP触发器"),
    SCRIPT("安全脚本节点"),
    SUB_PROCESS("子流程节点"),
    NOTIFICATION("通知推送节点"),
    END("结束节点");

    private final String label;

    NodeType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isGateway() {
        return this == EXCLUSIVE_GATEWAY || this == PARALLEL_GATEWAY || this == INCLUSIVE_GATEWAY;
    }

    public boolean isHumanTask() {
        return this == APPROVAL || this == HANDLING;
    }

    public static NodeType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("COUNTERSIGN".equals(upper) || "USER_TASK".equals(upper) || "APPROVE".equals(upper)) {
            return APPROVAL;
        }
        if ("CONDITION".equals(upper) || "CONDITION_GATEWAY".equals(upper)) {
            return EXCLUSIVE_GATEWAY;
        }
        if ("NOTIFY".equals(upper)) {
            return NOTIFICATION;
        }
        for (NodeType type : values()) {
            if (type.name().equals(upper)) {
                return type;
            }
        }
        return null;
    }
}
