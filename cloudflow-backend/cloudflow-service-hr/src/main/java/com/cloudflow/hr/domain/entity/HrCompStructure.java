package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName(value = "hr_comp_structure", autoResultMap = true)
public class HrCompStructure implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String structureCode;

    private String structureName;

    private String description;

    private Integer status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private JsonNode componentConfig;
}
