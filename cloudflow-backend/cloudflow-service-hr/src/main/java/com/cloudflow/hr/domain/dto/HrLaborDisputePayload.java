package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrLaborDisputePayload {

    private Long id;

    private Long tenantId;
    private String disputeNo;
    private Long applicantEmployeeId;
    private String applicantExternalName;

    @EncryptField
    private String applicantExternalPhone;

    private String disputeType;
    private BigDecimal claimAmount;
    private String claimDescription;
    private String status;
    private String processInstanceId;
    private LocalDate openedAt;
    private LocalDate closedAt;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
