package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrTalentReviewPayload {

    private Long id;

    private Long tenantId;
    private String reviewNo;
    private String reviewName;
    private Integer reviewYear;
    private String cycleType;
    private String scopeType;
    private String scopeValue;
    private Long performanceSourceObjectiveId;
    private Long ownerId;
    private LocalDate deadline;
    private String status;
    private String processInstanceId;
    private LocalDateTime publishTime;
    private String description;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
