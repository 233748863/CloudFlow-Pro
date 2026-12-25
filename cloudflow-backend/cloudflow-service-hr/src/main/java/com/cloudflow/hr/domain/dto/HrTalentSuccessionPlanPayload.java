package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrTalentSuccessionPlanPayload {

    private Long id;

    private Long tenantId;
    private String planNo;
    private String planName;
    private Long positionId;
    private Long incumbentEmployeeId;
    private Integer keyRoleFlag;
    private String riskLevel;
    private String retentionRisk;
    private String description;
    private Long ownerId;
    private String status;
    private String processInstanceId;
    private LocalDateTime publishTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
