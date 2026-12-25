package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrPerformanceSalaryAdjustmentPayload {

    private Long id;

    private Long tenantId;
    private Long objectiveId;
    private Long employeeId;
    private Long compChangeId;

    @JsonIgnore
    @EncryptField
    private String adjustmentAmountText;

    private BigDecimal adjustmentAmount;
    private String reason;
    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    public BigDecimal getAdjustmentAmount() {
        if (adjustmentAmount == null && adjustmentAmountText != null) {
            adjustmentAmount = HrFieldCodec.parseDecimal(adjustmentAmountText);
        }
        return adjustmentAmount;
    }

    public void setAdjustmentAmount(BigDecimal adjustmentAmount) {
        this.adjustmentAmount = adjustmentAmount;
        this.adjustmentAmountText = HrFieldCodec.formatDecimal(adjustmentAmount);
    }
}
