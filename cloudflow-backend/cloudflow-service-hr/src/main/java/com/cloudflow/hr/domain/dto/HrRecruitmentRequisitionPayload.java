package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrRecruitmentRequisitionPayload {

    private Long id;

    private Long tenantId;
    private String requisitionNo;
    private String title;
    private Long deptId;
    private Long positionId;
    private Integer headcount;
    private Integer hiredCount;

    @JsonIgnore
    @EncryptField
    private String salaryMinText;

    private BigDecimal salaryMin;

    @JsonIgnore
    @EncryptField
    private String salaryMaxText;

    private BigDecimal salaryMax;
    private LocalDate expectedArrivalDate;
    private String reason;
    private String requirements;
    private String status;
    private String processInstanceId;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public BigDecimal getSalaryMin() {
        if (salaryMin == null && salaryMinText != null) {
            salaryMin = HrFieldCodec.parseDecimal(salaryMinText);
        }
        return salaryMin;
    }

    public void setSalaryMin(BigDecimal salaryMin) {
        this.salaryMin = salaryMin;
        this.salaryMinText = HrFieldCodec.formatDecimal(salaryMin);
    }

    public BigDecimal getSalaryMax() {
        if (salaryMax == null && salaryMaxText != null) {
            salaryMax = HrFieldCodec.parseDecimal(salaryMaxText);
        }
        return salaryMax;
    }

    public void setSalaryMax(BigDecimal salaryMax) {
        this.salaryMax = salaryMax;
        this.salaryMaxText = HrFieldCodec.formatDecimal(salaryMax);
    }
}
