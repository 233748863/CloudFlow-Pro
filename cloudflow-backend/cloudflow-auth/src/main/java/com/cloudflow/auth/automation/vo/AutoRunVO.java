package com.cloudflow.auth.automation.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自动化运行轨迹主记录视图。
 */
@Data
public class AutoRunVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long runId;
    private Long ruleId;
    private String ruleCode;
    private String ruleName;
    private String traceId;
    private Integer cascadeDepth;
    private String triggerEventId;
    private String triggerEventType;
    private String triggerPayloadJson;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resumeTime;
    private String errorMessage;
    private Long durationMs;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startedTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishedTime;
}
