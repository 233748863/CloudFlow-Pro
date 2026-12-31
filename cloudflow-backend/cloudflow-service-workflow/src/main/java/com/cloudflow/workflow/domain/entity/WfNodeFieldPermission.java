package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_node_field_permission")
public class WfNodeFieldPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String definitionVersionId;
    private String nodeKey;
    private String fieldId;
    private Integer visibleFlag;
    private Integer editableFlag;
    private Integer requiredFlag;
    private String maskRule;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
