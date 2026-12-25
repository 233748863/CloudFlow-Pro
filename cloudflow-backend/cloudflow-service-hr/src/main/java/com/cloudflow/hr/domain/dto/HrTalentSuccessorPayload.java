package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrTalentSuccessorPayload {

    private Long id;

    private Long tenantId;
    private Long planId;
    private Long employeeId;
    private String readiness;
    private Integer rankOrder;
    private Long talentReviewParticipantId;
    private String developmentGap;
    private String retentionAction;
    private String status;
    private LocalDateTime notifiedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
