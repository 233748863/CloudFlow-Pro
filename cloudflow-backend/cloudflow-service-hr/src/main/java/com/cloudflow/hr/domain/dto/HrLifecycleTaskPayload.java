package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrLifecycleTaskPayload {

    private Long id;

    private Long tenantId;
    private Long applicationId;
    private String taskName;
    private String taskType;
    private Long ownerId;
    private LocalDate dueDate;
    private String status;
    private String remark;
    private LocalDateTime completedTime;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
