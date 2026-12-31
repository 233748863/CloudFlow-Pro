package com.cloudflow.workflow.domain.enums;

/**
 * 任务形态枚举。
 */
public enum TaskKind {
    NORMAL("常规审批"),
    HANDLING("经办办理"),
    COUNTERSIGN("会签任务"),
    ADD_SIGN("加签任务"),
    CONSULT("委派征询");

    private final String label;

    TaskKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
