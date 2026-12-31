package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_definition_version")
public class WfDefinitionVersion implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String versionId;
    private Long tenantId;
    private String definitionId;
    private String processKey;
    private Integer versionNo;
    private String semanticVersion;
    private String status;
    private String formId;
    private Integer formVersionNo;
    private String graphJson;
    private String settingsJson;
    private String modelDigest;
    private String changeType;
    private String changeLog;
    private Integer isRollback;
    private Integer rollbackFromVer;
    private Long publishedBy;
    private String publishedByName;
    private LocalDateTime publishedAt;
    private String createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
