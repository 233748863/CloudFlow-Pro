package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_definition")
public class WfDefinition implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String definitionId;
    private Long tenantId;
    private String processKey;
    private String processName;
    private Long categoryId;
    private String businessType;
    private String icon;
    private String description;
    private String tagsJson;
    private String activeVersionId;
    private Integer activeVersionNo;
    private String draftVersionId;
    private String startPermType;
    private String startPermJson;
    private String status;
    private LocalDateTime archivedAt;
    private String archivedBy;
    private String templateId;
    private Long deptId;
    @Version
    private Integer lockVersion;
    @TableLogic
    private Integer deleted;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
