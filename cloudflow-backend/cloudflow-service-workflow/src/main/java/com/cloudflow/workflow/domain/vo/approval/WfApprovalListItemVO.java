package com.cloudflow.workflow.domain.vo.approval;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程审批中心表格行强类型 VO（覆盖待办/已办/我发起/抄送/草稿箱五类视图）。
 */
@Data
public class WfApprovalListItemVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String taskId;
    private String instanceId;
    private String draftId;
    private String definitionId;
    private Long copyId;
    private Integer lockVersion;
    private String processNo;
    private String title;
    private String processDefKey;
    private String processName;
    private String category;
    private String nodeKey;
    private String nodeName;
    private String taskKind;
    private String status;
    private String instanceStatus;
    private String priority;
    private String businessKey;
    private Long startUserId;
    private String startUserName;
    private Long assigneeId;
    private String assigneeName;
    private String action;
    private String comment;
    private Integer isTimeout;
    private Integer isRead;
    private Integer durationSeconds;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
