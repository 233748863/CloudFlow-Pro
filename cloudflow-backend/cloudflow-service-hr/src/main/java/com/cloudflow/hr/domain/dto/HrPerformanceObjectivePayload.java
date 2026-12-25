package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrPerformanceObjectivePayload {

    private Long id;

    private Long tenantId;
    private String objectiveNo;
    private String cycleName;
    private LocalDate cycleStartDate;
    private LocalDate cycleEndDate;
    private String objectiveName;
    private Long ownerEmployeeId;

    private JsonNode metricConfig;

    private String status;
    private String planProcessInstanceId;
    private String resultProcessInstanceId;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
