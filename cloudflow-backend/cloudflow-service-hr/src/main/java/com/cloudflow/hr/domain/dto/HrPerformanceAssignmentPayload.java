package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrPerformanceAssignmentPayload {

    private Long id;

    private Long tenantId;
    private Long objectiveId;
    private Long parentId;
    private String assigneeType;
    private Long assigneeId;
    private String assigneeName;
    private BigDecimal targetValue;
    private BigDecimal actualValue;
    private BigDecimal weight;
    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
