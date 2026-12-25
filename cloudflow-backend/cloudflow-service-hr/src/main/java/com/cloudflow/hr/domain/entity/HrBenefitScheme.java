package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName(value = "hr_benefit_scheme", autoResultMap = true)
public class HrBenefitScheme implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String schemeCode;

    private String schemeName;

    private String city;

    private LocalDate effectiveDate;

    private Integer status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private JsonNode benefitConfig;
}
