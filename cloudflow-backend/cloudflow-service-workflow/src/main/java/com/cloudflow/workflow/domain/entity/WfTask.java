package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_task")
public class WfTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String taskId;
    private Long tenantId;
    private String instanceId;
    private Long nodeExecutionId;
    private String nodeKey;
    private String nodeName;
    private String taskKind;
    private String signMode;
    private String parentTaskId;
    private String countersignGroupId;
    private Long assigneeId;
    private String assigneeName;
    private Long proxyUserId;
    private String proxyUserName;
    private String agentRuleId;
    private Long disabledFromUserId;
    private Integer disabledReleaseVer;
    private String status;
    private String priority;
    private LocalDateTime readAt;
    private LocalDateTime createTime;
    private LocalDateTime claimTime;
    private LocalDateTime completeTime;
    private Long waitMs;
    private Long handleMs;
    private LocalDateTime dueTime;
    private LocalDateTime nextCheckTime;
    private Integer slaLevel;
    private Integer isTimeout;
    private String executionContextJson;
    @Version
    private Integer lockVersion;
}
