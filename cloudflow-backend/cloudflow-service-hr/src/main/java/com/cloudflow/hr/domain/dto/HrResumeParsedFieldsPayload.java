package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * HR-P1-1 简历解析字段。
 */
@Data
public class HrResumeParsedFieldsPayload {

    private Long id;

    private Long tenantId;
    private Long candidateId;
    private String resumeUrl;
    private String parsedName;
    private String parsedPhone;
    private String parsedEmail;
    private String parsedEducation;
    private String parsedSchool;

    private List<String> parsedSkills;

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
