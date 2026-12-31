package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_form_version")
public class WfFormVersion implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String formVersionId;
    private Long tenantId;
    private String formId;
    private String formKey;
    private Integer versionNo;
    private String schemaJson;
    private String schemaDigest;
    private String changeLog;
    private Integer isRollback;
    private Integer rollbackFromVer;
    private String createBy;
    private LocalDateTime createTime;
}
