package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_task_action_log")
public class WfTaskActionLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String actionId;
    private Long tenantId;
    private String instanceId;
    private String taskId;
    private String nodeKey;
    private String nodeName;
    private String actionType;
    private Long operatorId;
    private String operatorName;
    private Long onBehalfOfUserId;
    private String onBehalfOfUserName;
    private String targetUserIdsJson;
    private String comment;
    private String signatureFileId;
    private String verifiedMode;
    private String formDeltaJson;
    private Long durationMs;
    private String lastUrgeActionId;
    private String sourceChannel;
    private String sourceDedupKey;
    private LocalDateTime createTime;
}
