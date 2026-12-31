package com.cloudflow.workflow.domain.vo.approval;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class ApprovalVos {

    private ApprovalVos() {
    }

    @Data
    public static class TabCountsVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private long todoCount;
        private long doneCount;
        private long initiatedCount;
        private long ccUnreadCount;
        private long ccTotalCount;
        private long draftCount;
        private long urgentCount;
        private long timeoutCount;
    }

    @Data
    public static class TaskListResponseVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private TabCountsVO counts;
        private PageResult<ApprovalTaskItemVO> page;
    }

    @Data
    public static class ApprovalTaskItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String taskId;
        private String instanceId;
        private String draftId;
        private Long copyId;
        private String definitionId;
        private String processKey;
        private String processNo;
        private String processName;
        private String title;
        private String categoryName;
        private String businessModule;
        private String businessType;
        private String businessTypeLabel;
        private Long businessId;
        private String businessNo;
        private String nodeKey;
        private String nodeName;
        private String taskKind;
        private String signMode;
        private String status;
        private String instanceStatus;
        private String priority;
        private Long startUserId;
        private String startUserName;
        private String startDeptName;
        private Long assigneeId;
        private String assigneeName;
        private Long proxyUserId;
        private String proxyUserName;
        private Boolean isProxyTask;
        private Integer isTimeout;
        private Integer slaLevel;
        private Integer isRead;
        private Long stayMinutes;
        private Integer slaPercentUsed;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime completeTime;
    }

    @Data
    public static class ApprovalWorkspaceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private InstanceSummaryVO instance;
        private CurrentTaskVO currentTask;
        private BusinessCardVO businessCard;
        private FormSchemaDsl formSchema;
        private Map<String, Object> formData = new LinkedHashMap<>();
        private Map<String, FieldPermissionVO> fieldPermissions = new LinkedHashMap<>();
        private List<AttachmentVO> attachments = new ArrayList<>();
        private List<LinkedInstanceSummaryVO> linkedInstances = new ArrayList<>();
        private List<String> allowedActions = new ArrayList<>();
        private List<String> allowedRejectStrategies = new ArrayList<>();
        private List<RewindTargetVO> rewindTargets = new ArrayList<>();
        private VerificationRequirementVO verification;
        private WorkflowGraphDsl graph;
        private List<String> completedNodeKeys = new ArrayList<>();
        private List<String> activeNodeKeys = new ArrayList<>();
        private List<String> rejectedNodeKeys = new ArrayList<>();
        private List<TrailStepVO> trail = new ArrayList<>();
        private List<SwimlaneItemVO> swimlanes = new ArrayList<>();
        private List<WaterfallItemVO> waterfall = new ArrayList<>();
        private List<CommentItemVO> comments = new ArrayList<>();
        private CountersignProgressVO countersign;
    }

    @Data
    public static class InstanceSummaryVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String definitionId;
        private String definitionVersionId;
        private String processKey;
        private String processNo;
        private String processName;
        private String title;
        private String status;
        private String priority;
        private Long startUserId;
        private String startUserName;
        private Long startDeptId;
        private String startDeptName;
        private Integer starterLeft;
        private String currentNodeKeys;
        private String currentNodeNames;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        private Long durationMs;
    }

    @Data
    public static class CurrentTaskVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String taskId;
        private String nodeKey;
        private String nodeName;
        private String taskKind;
        private String signMode;
        private String status;
        private Long assigneeId;
        private String assigneeName;
        private Long proxyUserId;
        private String proxyUserName;
        private Integer isTimeout;
        private Integer slaLevel;
        private Integer slaPercentUsed;
        private Boolean commentRequiredOnApprove;
        private Boolean commentRequiredOnReject;
        private List<String> handlingRequiredFields = new ArrayList<>();
        private String voucherHint;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
    }

    @Data
    public static class BusinessCardVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String businessModule;
        private String businessType;
        private String businessTypeLabel;
        private Long businessId;
        private String businessNo;
        private String detailRoute;
        private List<SummaryFieldVO> fields = new ArrayList<>();
    }

    @Data
    public static class SummaryFieldVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String key;
        private String label;
        private String value;
    }

    @Data
    public static class FieldPermissionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fieldId;
        private boolean visible;
        private boolean editable;
        private boolean required;
        private String maskRule;
    }

    @Data
    public static class AttachmentVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fileId;
        private String fieldPath;
        private String fieldLabel;
        private String fileName;
        private Long size;
        private String extension;
        private String downloadUrl;
    }

    @Data
    public static class LinkedInstanceSummaryVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String direction;
        private String fieldId;
        private String instanceId;
        private String processNo;
        private String processName;
        private String title;
        private String status;
        private boolean exclusiveLocked;
    }

    @Data
    public static class RewindTargetVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String nodeName;
    }

    @Data
    public static class VerificationRequirementVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean requireSignature;
        private boolean allowReuseSignature;
        private String lastSignatureFileId;
        private String secondaryAuth = "NONE";
    }

    @Data
    public static class TrailStepVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String actionId;
        private String taskId;
        private String nodeKey;
        private String nodeName;
        private String actionType;
        private String actionLabel;
        private String status;
        private Long operatorId;
        private String operatorName;
        private String operatorDeptName;
        private Long onBehalfOfUserId;
        private String onBehalfOfUserName;
        private String comment;
        private String signatureFileId;
        private String verifiedMode;
        private String sourceChannel;
        private Long durationMs;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }

    @Data
    public static class SwimlaneItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String laneId;
        private String laneName;
        private String nodeKey;
        private String nodeName;
        private String nodeType;
        private String assigneeName;
        private String status;
        private Long durationMs;
        private int order;
    }

    @Data
    public static class WaterfallItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String nodeName;
        private String nodeType;
        private String executorName;
        private String status;
        private Long waitMs;
        private Long handleMs;
        private Long totalMs;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
    }

    @Data
    public static class CommentItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String actionId;
        private Long operatorId;
        private String operatorName;
        private String content;
        private List<Long> mentionUserIds = new ArrayList<>();
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }

    @Data
    public static class CountersignProgressVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String groupId;
        private String signMode;
        private Integer passPercent;
        private Integer totalCount;
        private Integer votedCount;
        private Integer approveCount;
        private Integer rejectCount;
        private BigDecimal totalWeight;
        private BigDecimal approveWeight;
        private BigDecimal passWeight;
        private String status;
        private List<CountersignVoteVO> votes = new ArrayList<>();
    }

    @Data
    public static class CountersignVoteVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long voterId;
        private String voterName;
        private String voteResult;
        private BigDecimal voteWeight;
        private String comment;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime voteTime;
    }

    @Data
    public static class ActionResultVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String taskId;
        private String instanceStatus;
        private String message;
    }

    @Data
    public static class BatchActionResultVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private int total;
        private int successCount;
        private int failedCount;
        private List<String> failedTaskIds = new ArrayList<>();
        private List<String> errors = new ArrayList<>();
    }

    @Data
    public static class SignatureVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fileId;
        private String previewUrl;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updatedAt;
    }

    @Data
    public static class AgentRuleVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String ruleId;
        private Long principalUserId;
        private String principalUserName;
        private Long agentUserId;
        private String agentUserName;
        private String agentMode;
        private List<String> definitionIds = new ArrayList<>();
        private List<String> definitionNames = new ArrayList<>();
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        private String reason;
        private String status;
        private Boolean activeNow;
        private Long agentTodoLoad;
    }

    @Data
    public static class AgentPreviewVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private int affectedTodoCount;
        private long agentCurrentTodoLoad;
        private List<String> conflicts = new ArrayList<>();
    }
}
