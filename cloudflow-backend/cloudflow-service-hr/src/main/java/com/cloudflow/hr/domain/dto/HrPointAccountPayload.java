package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrPointAccountPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Integer availablePoints;
    private Integer totalEarned;
    private Integer totalSpent;
    private Integer frozenPoints;
    private LocalDateTime lastActiveAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
