package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrWorkInjuryTreatmentPayload {

    private Long id;

    private Long tenantId;
    private Long injuryId;
    private String hospitalName;
    private LocalDate admitDate;
    private LocalDate dischargeDate;
    private BigDecimal totalCost;
    private BigDecimal insuranceCovered;
    private BigDecimal selfPaid;

    @EncryptField
    private String diagnosis;

    private String treatmentSummary;

    private List<Long> receipts;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
