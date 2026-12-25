package com.cloudflow.workflow.domain.vo.crm;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 供 CRM 内部调用的流程任务审批历史视图。
 */
@Data
public class InnerCrmWfHistoryVO implements Serializable {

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
