package com.cloudflow.workflow.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 工作流任务纯物理表实体（严格 1:1 映射 wf_task 表，零非表字段）。
 */
@Data
@TableName("wf_task")
public class WfTask implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId
    private String taskId;

    private Long tenantId;

    private String instanceId;

    private String nodeKey;

    private String nodeName;

    private Long assignee;

    private String assigneeName;

    private Long proxyUserId;

    private String agentSettingId;

    @JsonIgnore
    private String executionContext;

    @JsonIgnore
    private Long disabledFromUserId;

    @JsonIgnore
    private String disabledFromUserName;

    @JsonIgnore
    private Integer disabledReleaseVersion;

    @JsonIgnore
    private String disabledReleaseEventId;

    private String candidateRoles;

    /** 节点语义类型：APPROVAL / MANUAL */
    private String taskType = "APPROVAL";

    /** 正交任务形态：NORMAL / COUNTERSIGN / ADD_SIGN / CONSULT */
    private String taskKind = "NORMAL";

    /** 父任务ID（加签/委派源任务） */
    private String parentTaskId;

    /** 会签分组ID */
    private String countersignGroupId;

    /** 状态：TODO / DONE / CANCELLED */
    private String status;

    @TableField("lock_version")
    @Version
    private Integer version;

    private String priority;

    private Integer isTimeout;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextCheckTime;
}
