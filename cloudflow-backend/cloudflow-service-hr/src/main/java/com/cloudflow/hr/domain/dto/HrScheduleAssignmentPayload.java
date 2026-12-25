package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrScheduleAssignmentPayload {

    private Long id;

    private Long tenantId;
    private String targetType;
    private Long targetId;
    private String targetName;
    private Long ruleId;
    private Long shiftId;
    private Long sourceShiftRequestId;
    private LocalDate scheduleDate;
    private LocalDate effectiveStart;
    private LocalDate effectiveEnd;
    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
