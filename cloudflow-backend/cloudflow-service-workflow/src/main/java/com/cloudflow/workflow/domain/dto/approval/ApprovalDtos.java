package com.cloudflow.workflow.domain.dto.approval;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class ApprovalDtos {

    private ApprovalDtos() {
    }

    @Data
    public static class TaskListQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        /** TODO / DONE / INITIATED / CC / DRAFTS */
        private String tab = "TODO";
        private String keyword;
        private Long categoryId;
        private String businessModule;
        private String businessType;
        private String priority;
        private String status;
        private Boolean timeoutOnly;
        private Boolean nearTimeoutOnly;
        private Boolean proxyOnly;
        private Long startUserId;
        private String startDateFrom;
        private String startDateTo;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    @Data
    public static class TaskActionReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String comment;
        private Map<String, Object> formData;
        private String signatureFileId;
        private String verifyMode;
        private String verifyCode;
        /** 驳回策略: TO_INITIATOR / TO_PREVIOUS_NODE / TO_SPECIFIED_NODE / RETURN_TO_CURRENT / TERMINATE */
        private String rejectStrategy;
        private String targetNodeKey;
        /** 转办/征询目标用户 */
        private Long targetUserId;
        /** 加签/减签目标用户列表 */
        private List<Long> targetUserIds;
        /** 加签类型: BEFORE / AFTER / PARALLEL */
        private String addSignType;
        private String sourceChannel = "WEB";
    }

    @Data
    public static class BatchApproveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<String> taskIds;
        private String comment;
        private String signatureFileId;
    }

    @Data
    public static class InstanceControlReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String reason;
    }

    @Data
    public static class CommentCreateReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String content;
        private List<Long> mentionUserIds;
    }

    @Data
    public static class CopyReadReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<Long> copyIds;
        private Boolean markAll;
    }

    @Data
    public static class SignatureSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fileId;
        private String dataUrl;
    }

    @Data
    public static class AgentRuleSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long agentUserId;
        private String agentMode = "AGENT";
        private List<String> definitionIds;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        private String reason;
        private String status = "ACTIVE";
    }
}
