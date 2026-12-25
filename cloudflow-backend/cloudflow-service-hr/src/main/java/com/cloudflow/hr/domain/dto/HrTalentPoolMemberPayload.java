package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrTalentPoolMemberPayload {

    private Long id;

    private Long tenantId;
    private Long poolId;
    private Long employeeId;
    private LocalDateTime joinedAt;
    private Long joinedReviewId;
    private LocalDateTime exitAt;
    private String exitReason;
    private String status;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
