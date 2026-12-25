package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrCertificateRequestPayload {

    private Long id;

    private Long tenantId;
    private String requestNo;
    private Long employeeId;
    private String certificateType;
    private String purpose;
    private String language;
    private String recipientOrg;
    private Integer copies;
    private String status;
    private String processInstanceId;
    private LocalDateTime issuedAt;
    private Long pdfFileId;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
