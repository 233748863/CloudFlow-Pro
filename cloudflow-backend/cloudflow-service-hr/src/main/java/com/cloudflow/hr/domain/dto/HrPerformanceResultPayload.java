package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrPerformanceResultPayload {

    private Long id;

    private Long tenantId;
    private Long objectiveId;
    private Long assignmentId;
    private Long employeeId;
    private BigDecimal score;
    private String grade;
    private String summary;
    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
