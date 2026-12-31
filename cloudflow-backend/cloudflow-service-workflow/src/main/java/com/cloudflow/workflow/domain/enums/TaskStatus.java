package com.cloudflow.workflow.domain.enums;

/**
 * 任务状态枚举。
 */
public enum TaskStatus {
    TODO("待处理"),
    COMPLETED("已完成"),
    REJECTED("已驳回"),
    TRANSFERRED("已转办"),
    CANCELLED("已取消"),
    SUSPENDED("已挂起");

    private final String label;

    TaskStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == REJECTED || this == TRANSFERRED || this == CANCELLED;
    }
}
