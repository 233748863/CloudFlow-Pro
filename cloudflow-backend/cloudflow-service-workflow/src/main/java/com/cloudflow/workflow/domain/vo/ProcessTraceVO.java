package com.cloudflow.workflow.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程实例追踪视图（强类型 VO）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessTraceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String instanceId;
    private String status;
    private List<String> finished;
    private List<String> active;
    private List<TraceHistoryItemVO> historyDetails;
    private List<TraceActiveItemVO> activeDetails;
    private List<TraceParallelBranchVO> parallelBranches;
    private List<WorkflowGatewayTrace> gatewayRounds;
    private List<Map<String, Object>> stepsDetail;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TraceHistoryItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String historyId;
        private String taskId;
        private String nodeKey;
        private String nodeName;
        private String nodeType;
        private Long operatorId;
        private String operatorName;
        private Long onBehalfOfUserId;
        private String onBehalfOfUserName;
        private String action;
        private String taskType;
        private String comment;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime completeTime;
        private Long durationSeconds;
        private Boolean adminOverride;
        private String originalAssigneeId;
        private String originalAssigneeName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime lastUrgeTime;
        private Long urgeElapsedSeconds;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TraceActiveItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String taskId;
        private String taskType;
        private String nodeKey;
        private String nodeName;
        private String nodeType;
        private Long assignee;
        private Long assigneeId;
        private String assigneeName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        private Boolean allowUrge;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TraceParallelBranchVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String nodeName;
        private String assignee;
    }
}
