package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Data
@TableName(value = "hr_resume_parsed_fields", autoResultMap = true)
public class HrResumeParsedFields implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long candidateId;

    private String resumeUrl;

    private String parsedName;

    private String parsedPhone;

    private String parsedEmail;

    private String parsedEducation;

    private String parsedSchool;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> parsedSkills;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private JsonNode parsedExperiences;

    private String rawText;

    private BigDecimal confidence;

    private String reviewStatus;

    private Long reviewerId;

    private String reviewerName;

    private LocalDateTime reviewTime;

    private String parseError;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
