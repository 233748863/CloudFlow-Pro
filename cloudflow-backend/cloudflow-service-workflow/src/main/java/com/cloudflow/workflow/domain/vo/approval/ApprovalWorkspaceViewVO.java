package com.cloudflow.workflow.domain.vo.approval;

import com.cloudflow.workflow.domain.vo.CountersignProgressVO;
import com.cloudflow.workflow.domain.vo.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.FlowchartVO;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 沉浸式审批办理抽屉单接口聚合视图 VO（GET /workflow/approval-views/{instanceId}）。
 */
@Data
public class ApprovalWorkspaceViewVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private InstanceSummary instance;
    private CurrentTask currentTask;
    private FormView formView;
    private BusinessCard businessCard;
    private TraceView traceView;

    @Data
    public static class InstanceSummary implements Serializable {
        private static final long serialVersionUID = 1L;

        private String instanceId;
        private String definitionId;
        private String processDefKey;
        private String processName;
        private String category;
        private String processNo;
        private String title;
        private String businessKey;
        private String status;
        private String priority;
        private Long startUserId;
        private String startUserName;
        private Long deptId;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        private Long elapsedSeconds;
    }

    @Data
    public static class CurrentTask implements Serializable {
        private static final long serialVersionUID = 1L;

        private String taskId;
        private String nodeKey;
        private String nodeName;
        private String taskType;
        private String taskKind;
        private String status;
        private Long assigneeId;
        private String assigneeName;
        private Long proxyUserId;
        private Integer isTimeout;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
        private AllowedActions allowedActions;
        private List<RejectableNode> rejectableNodes;
        private List<String> rejectStrategies;
        private CountersignProgressVO countersignProgress;
    }

    @Data
    public static class AllowedActions implements Serializable {
        private static final long serialVersionUID = 1L;

        private boolean canApprove;
        private boolean canReject;
        private boolean canTransfer;
        private boolean canConsult;
        private boolean canAddSign;
        private boolean canRemoveSign;
        private boolean canWithdraw;
        private boolean canUrge;
        private boolean canTerminate;
    }

    @Data
    public static class RejectableNode implements Serializable {
        private static final long serialVersionUID = 1L;

        private String nodeKey;
        private String nodeName;
    }

    @Data
    public static class FormView implements Serializable {
        private static final long serialVersionUID = 1L;

        private String formId;
        private String formName;
        private Integer formVersion;
        private String nodeKey;
        private JsonNode fields;
        private Map<String, Object> formData;
        private List<FieldPermissionVO> fieldPermissions;
        private List<String> editableFields;
        private List<String> requiredFields;
        private List<AttachmentItem> attachments;
    }

    @Data
    public static class AttachmentItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String attachmentId;
        private String fileName;
        private String filePath;
        private Long fileSize;
        private String fileType;
        private String uploaderName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime uploadTime;
    }

    @Data
    public static class BusinessCard implements Serializable {
        private static final long serialVersionUID = 1L;

        private String businessType;
        private String businessKey;
        private String summaryTitle;
        private String routePath;
        private List<BusinessCardField> fields;
    }

    @Data
    public static class BusinessCardField implements Serializable {
        private static final long serialVersionUID = 1L;

        private String label;
        private String value;
    }

    @Data
    public static class TraceView implements Serializable {
        private static final long serialVersionUID = 1L;

        private List<TraceItem> histories;
        private List<ActiveNode> activeNodes;
        private FlowchartVO flowchart;
    }

    @Data
    public static class TraceItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String historyId;
        private String taskId;
        private String nodeKey;
        private String nodeName;
        private Long operatorId;
        private String operatorName;
        private String onBehalfOfUserName;
        private String action;
        private String taskType;
        private String comment;
        private Integer durationSeconds;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }

    @Data
    public static class ActiveNode implements Serializable {
        private static final long serialVersionUID = 1L;

        private String taskId;
        private String nodeKey;
        private String nodeName;
        private Long assigneeId;
        private String assigneeName;
        private String status;
        private Integer isTimeout;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
    }
}
