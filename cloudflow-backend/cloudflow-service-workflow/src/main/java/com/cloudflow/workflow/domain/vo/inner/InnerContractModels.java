package com.cloudflow.workflow.domain.vo.inner;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 跨服务内部查询契约模型（与 HR / OA / CRM 既有调用方 100% 兼容）。
 */
public final class InnerContractModels {

    private InnerContractModels() {
    }

    @Data
    public static class DefinitionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String modelJson;
        private Integer version;
        private Integer lockVersion;
    }

    @Data
    public static class InstanceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String status;
        private Long startUserId;
        private String variables;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;
        private LocalDateTime endTime;
    }

    @Data
    public static class InstanceCheckReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long tenantId;
        private String instanceId;
        private Long startUserId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String businessType;
        private String businessId;
        private Long settlementId;
        private Integer settlementRevision;
        private boolean forUpdate;
    }

    @Data
    public static class DecisionCheckReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long tenantId;
        private String instanceId;
        private String status;
        private Long actor;
        private Long excludedActor;
        private String businessKey;
        private String businessType;
        private String businessId;
        private String nodeId;
        private String mode;
    }

    @Data
    public static class TaskBusinessReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long tenantId;
        private String taskId;
        private Long userId;
        private String businessType;
        private boolean requireTodo;
        private String mode;
    }

    @Data
    public static class TaskBusinessVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String taskId;
        private String nodeKey;
        private String status;
        private String instanceStatus;
        private String businessType;
        private String businessId;
    }

    @Data
    public static class CrmDefinitionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String processKey;
        private String processName;
        private Integer version;
        private String status;
        private String modelJson;
        private String formId;
        private Boolean latest;
        private Boolean archived;
    }

    @Data
    public static class CrmInstanceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String title;
        private String processNo;
        private Long startUserId;
        private String startUserName;
        private String status;
        private String variables;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
    }

    @Data
    public static class CrmHistoryVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String historyId;
        private String taskId;
        private String instanceId;
        private String nodeKey;
        private String nodeName;
        private Long operatorId;
        private String operatorName;
        private Long onBehalfOfUserId;
        private String onBehalfOfUserName;
        private String action;
        private String taskType;
        private String comment;
        private Integer durationSeconds;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }

    @Data
    public static class WorkplacePendingVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private int pendingCount;
        private int overdueCount;
        private int urgentCount;
        private List<PendingTaskBrief> items;
    }

    @Data
    public static class PendingTaskBrief implements Serializable {
        private static final long serialVersionUID = 1L;
        private String taskId;
        private String instanceId;
        private String processNo;
        private String title;
        private String processName;
        private String nodeName;
        private String startUserName;
        private String priority;
        private Integer isTimeout;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
    }
}
