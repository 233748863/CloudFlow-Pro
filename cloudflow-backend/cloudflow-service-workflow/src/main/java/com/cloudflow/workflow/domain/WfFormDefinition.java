package com.cloudflow.workflow.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 低代码表单定义纯物理表实体（严格 1:1 映射 wf_form_definition 表，唯一标准列 form_schema）。
 */
@Data
@TableName("wf_form_definition")
public class WfFormDefinition implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String formId;

    private Long tenantId;

    private String formName;

    private String formKey;

    /** 表单 Schema JSON（唯一标准定义列） */
    private String formSchema;

    private String status;

    private Integer version;

    @TableField("version_lock")
    @Version
    private Integer versionLock;

    private Integer isLatest;

    private String checksum;

    private String changeLog;

    private String changeType;

    private Integer isRollback;

    private Integer rollbackFromVersion;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
