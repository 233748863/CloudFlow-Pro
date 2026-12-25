package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrCompChangePayload {

    private Long id;

    private Long tenantId;
    private String changeNo;
    private Long employeeId;
    private String changeType;
    private Long salaryComponentId;
    private Long payrollPeriodId;
    private String sourceBizType;
    private String sourceBizId;

    @JsonIgnore
    @EncryptField
    private String beforeTotalText;

    private BigDecimal beforeTotal;

    @JsonIgnore
    @EncryptField
    private String afterTotalText;

    private BigDecimal afterTotal;

    @JsonIgnore
    @EncryptField
    private String changeAmountText;

    private BigDecimal changeAmount;
    private LocalDate effectiveDate;
    private String reason;
    private String status;
    private String processInstanceId;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public BigDecimal getBeforeTotal() {
        if (beforeTotal == null && beforeTotalText != null) {
            beforeTotal = HrFieldCodec.parseDecimal(beforeTotalText);
        }
        return beforeTotal;
    }

    public void setBeforeTotal(BigDecimal beforeTotal) {
        this.beforeTotal = beforeTotal;
        this.beforeTotalText = HrFieldCodec.formatDecimal(beforeTotal);
    }

    public BigDecimal getAfterTotal() {
        if (afterTotal == null && afterTotalText != null) {
            afterTotal = HrFieldCodec.parseDecimal(afterTotalText);
        }
        return afterTotal;
    }

    public void setAfterTotal(BigDecimal afterTotal) {
        this.afterTotal = afterTotal;
        this.afterTotalText = HrFieldCodec.formatDecimal(afterTotal);
    }

    public BigDecimal getChangeAmount() {
        if (changeAmount == null && changeAmountText != null) {
            changeAmount = HrFieldCodec.parseDecimal(changeAmountText);
        }
        return changeAmount;
    }

    public void setChangeAmount(BigDecimal changeAmount) {
        this.changeAmount = changeAmount;
        this.changeAmountText = HrFieldCodec.formatDecimal(changeAmount);
    }
}
