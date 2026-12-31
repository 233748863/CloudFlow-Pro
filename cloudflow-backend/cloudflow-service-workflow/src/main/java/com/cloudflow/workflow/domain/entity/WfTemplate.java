package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_template")
public class WfTemplate implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String templateId;
    private Long tenantId;
    private Long categoryId;
    private String name;
    private String description;
    private String icon;
    private String tagsJson;
    private String graphJson;
    private String formSchemaJson;
    private Integer isSystem;
    private Integer usageCount;
    private String status;
    @Version
    private Integer lockVersion;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
