package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrTrainingInstructorPayload {

    private Long id;

    private Long tenantId;
    private String instructorName;
    private String instructorType;
    private Long employeeId;
    private String expertise;
    private String bio;
    private String contact;
    private BigDecimal hourlyRate;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
