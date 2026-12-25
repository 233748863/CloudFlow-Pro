package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrTrainingEnrollmentPayload {

    private Long id;

    private Long tenantId;
    private Long sessionId;
    private Long employeeId;
    private String enrollType;
    private String status;
    private String processInstanceId;
    private Boolean attended;
    private LocalDateTime checkInTime;
    private String completionStatus;
    private BigDecimal score;
    private String comment;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
