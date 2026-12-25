package com.cloudflow.hr.domain.dto;

import com.cloudflow.hr.config.HrSalaryJsonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class HrSalarySlipPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Long batchId;
    private String periodMonth;
    private BigDecimal grossTotal;
    private BigDecimal deductionTotal;
    private BigDecimal netTotal;
    private BigDecimal taxAmount;
    private BigDecimal benefitAmount;
    private BigDecimal cumulativeTaxableIncome;
    private BigDecimal cumulativeDeduction;
    private BigDecimal cumulativeTaxPayable;
    private BigDecimal cumulativeTaxPaid;
    private BigDecimal currentTax;

    private List<Map<String, Object>> components;

    private LocalDate payDate;
    private String status;
    private Boolean employeeConfirmed;
    private LocalDateTime confirmedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private String digestSha256;
    private Integer deleted;
    private Integer version;
}
