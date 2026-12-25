package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrWorkInjuryCompensationPayload {

    private Long id;

    private Long tenantId;
    private Long injuryId;
    private String itemType;
    private BigDecimal amount;
    private String paymentStatus;
    private LocalDateTime paidAt;

    @EncryptField
    private String bankAccount;

    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
