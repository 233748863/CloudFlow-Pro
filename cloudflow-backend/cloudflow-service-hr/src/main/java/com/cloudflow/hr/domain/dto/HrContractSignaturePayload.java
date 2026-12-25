package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrContractSignaturePayload {

    private Long id;

    private Long tenantId;
    private Long contractId;
    private String signerType;
    private Long signerId;
    private String signMethod;
    private String signStatus;
    private LocalDateTime signTime;
    private String ipAddress;
    private Long signatureFileId;
    private String processInstanceId;
    private LocalDateTime expireTime;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
