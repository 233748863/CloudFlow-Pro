package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrBankCardPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private String bankName;
    private String bankBranch;

    @EncryptField
    private String accountNo;

    private String accountHolder;
    private Boolean isPrimary;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
