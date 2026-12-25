package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrTrainingPlanPayload {

    private Long id;

    private Long tenantId;
    private String planNo;
    private String planName;
    private String planType;

    private Integer year;

    private Integer quarter;

    private Long deptId;
    private Long ownerId;
    private BigDecimal budget;
    private String status;
    private String description;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
