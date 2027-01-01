package com.cloudflow.auth.automation.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 自动化运行单步执行明细视图。
 */
@Data
public class AutoRunStepVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long stepRunId;
    private Long runId;
    private String nodeId;
    private String nodeName;
    private String nodeType;
    private Integer stepOrder;
    private String inputSnapshotJson;
    private String outputSnapshotJson;
    private String status;
    private String errorMessage;
    private Long durationMs;
}
