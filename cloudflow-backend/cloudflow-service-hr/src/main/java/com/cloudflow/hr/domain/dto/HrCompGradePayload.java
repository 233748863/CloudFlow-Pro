package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrCompGradePayload {

    private Long id;

    private Long tenantId;
    private String gradeCode;
    private String gradeName;
    private Long levelId;

    @JsonIgnore
    @EncryptField
    private String minSalaryText;

    private BigDecimal minSalary;

    @JsonIgnore
    @EncryptField
    private String midSalaryText;

    private BigDecimal midSalary;

    @JsonIgnore
    @EncryptField
    private String maxSalaryText;

    private BigDecimal maxSalary;
    private String currency;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    public BigDecimal getMinSalary() {
        if (minSalary == null && minSalaryText != null) {
            minSalary = HrFieldCodec.parseDecimal(minSalaryText);
        }
        return minSalary;
    }

    public void setMinSalary(BigDecimal minSalary) {
        this.minSalary = minSalary;
        this.minSalaryText = HrFieldCodec.formatDecimal(minSalary);
    }

    public BigDecimal getMidSalary() {
        if (midSalary == null && midSalaryText != null) {
            midSalary = HrFieldCodec.parseDecimal(midSalaryText);
        }
        return midSalary;
    }

    public void setMidSalary(BigDecimal midSalary) {
        this.midSalary = midSalary;
        this.midSalaryText = HrFieldCodec.formatDecimal(midSalary);
    }

    public BigDecimal getMaxSalary() {
        if (maxSalary == null && maxSalaryText != null) {
            maxSalary = HrFieldCodec.parseDecimal(maxSalaryText);
        }
        return maxSalary;
    }

    public void setMaxSalary(BigDecimal maxSalary) {
        this.maxSalary = maxSalary;
        this.maxSalaryText = HrFieldCodec.formatDecimal(maxSalary);
    }
}
