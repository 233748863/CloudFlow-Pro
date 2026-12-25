package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrWorkInjuryInvestigationPayload {

    private Long id;

    private Long tenantId;
    private Long injuryId;
    private Long investigatorId;
    private LocalDate investigationDate;

    private List<String> scenePhotos;

    private String witnessStatements;
    private String conclusion;
    private String responsibilityType;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
