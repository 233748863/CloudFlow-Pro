package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务操作统一强类型返回视图（审批/驳回/转办/委派/加减签/催办）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskActionResultVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String taskId;
    private String action;
    private String countersignResult;
    private String returnedTaskId;
    private Integer version;
    private Boolean waitingForAddSign;
    private Integer affectedCount;
    private String message;
}
