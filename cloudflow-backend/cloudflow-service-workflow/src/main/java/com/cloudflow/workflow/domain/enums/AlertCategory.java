package com.cloudflow.workflow.domain.enums;

/**
 * 统一告警大类枚举。
 */
public enum AlertCategory {
    SLA_TIMEOUT("SLA超时告警"),
    ENGINE_ANOMALY("引擎异常告警"),
    BIZ_RECONCILE("业务状态对账告警");

    private final String label;

    AlertCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
