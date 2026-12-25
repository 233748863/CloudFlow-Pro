package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrTaxDeductionPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private String deductionType;

    @JsonIgnore
    @EncryptField
    private String amountText;

    private BigDecimal amount;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String declareStatus;
    private String proofFileUrl;
    private Long verifyBy;
    private LocalDateTime verifyTime;
    private String rejectReason;
    private String remark;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public BigDecimal getAmount() {
        if (amount == null && amountText != null) {
            amount = HrFieldCodec.parseDecimal(amountText);
        }
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
        this.amountText = HrFieldCodec.formatDecimal(amount);
    }
}
