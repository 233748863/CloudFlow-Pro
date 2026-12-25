package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrDisputeEvidencePayload {

    private Long id;

    private Long tenantId;
    private Long disputeId;
    private String evidenceType;
    private Long fileId;
    private String fileName;
    private Long uploadedBy;
    private LocalDateTime uploadedAt;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
