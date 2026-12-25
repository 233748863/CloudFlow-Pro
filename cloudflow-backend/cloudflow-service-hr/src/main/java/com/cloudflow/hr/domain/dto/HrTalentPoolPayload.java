package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrTalentPoolPayload {

    private Long id;

    private Long tenantId;
    private String poolNo;
    private String poolName;
    private String poolType;
    private String description;
    private Long ownerId;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
