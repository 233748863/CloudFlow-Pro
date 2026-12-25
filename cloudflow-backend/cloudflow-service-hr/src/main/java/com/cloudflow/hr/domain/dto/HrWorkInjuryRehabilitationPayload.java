package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrWorkInjuryRehabilitationPayload {

    private Long id;

    private Long tenantId;
    private Long injuryId;
    private LocalDate returnDate;
    private String positionAdjustment;
    private Long newPositionId;
    private String abilityAssessment;
    private LocalDate followUpAt;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
