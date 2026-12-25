package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrEmployeeBenefitPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Long schemeId;

    @JsonIgnore
    @EncryptField
    private String baseAmountText;

    private BigDecimal baseAmount;
    private LocalDate effectiveDate;
    private String status;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public BigDecimal getBaseAmount() {
        if (baseAmount == null && baseAmountText != null) {
            baseAmount = HrFieldCodec.parseDecimal(baseAmountText);
        }
        return baseAmount;
    }

    public void setBaseAmount(BigDecimal baseAmount) {
        this.baseAmount = baseAmount;
        this.baseAmountText = HrFieldCodec.formatDecimal(baseAmount);
    }
}
