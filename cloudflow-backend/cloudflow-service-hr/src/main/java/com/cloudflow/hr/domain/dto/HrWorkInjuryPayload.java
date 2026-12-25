package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrWorkInjuryPayload {

    private Long id;

    private Long tenantId;
    private String injuryNo;
    private Long employeeId;
    private Long deptId;
    private LocalDateTime occurredAt;
    private String location;
    private String eventDescription;
    private String injuryPart;
    private String injuryLevel;
    private String status;
    private String processInstanceId;
    private LocalDateTime determinedAt;
    private Integer determinedGrade;
    private LocalDateTime closedAt;
    private String closeReason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
