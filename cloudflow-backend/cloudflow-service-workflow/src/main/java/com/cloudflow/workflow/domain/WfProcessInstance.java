package com.cloudflow.workflow.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 工作流流程实例纯物理表实体（严格 1:1 映射 wf_process_instance 表，零非表字段）。
 */
@Data
@TableName("wf_process_instance")
public class WfProcessInstance implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId
    private String instanceId;

    private Long tenantId;

    private String processDefKey;

    private Integer formVersion;

    private String definitionId;

    private String businessKey;

    private String title;

    @TableField("lock_version")
    @Version
    private Integer version;

    private Long startUserId;

    private String startUserName;

    private String status;

    private Integer starterLeft;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /** 业务表单数据 JSON（与引擎内部控制上下文正交分离） */
    private String formDataJson;

    /** 引擎运行时控制上下文 JSON（如 _wf_waits / _failedNodeKey 等内部状态） */
    private String engineContextJson;

    /** 流程变量 JSON 快照 */
    private String variables;

    private String priority;

    private String processNo;

    private Long deptId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @TableLogic
    @TableField(fill = FieldFill.INSERT)
    private Integer deleted;

    private String parentInstanceId;

    private String parentNodeKey;
}
