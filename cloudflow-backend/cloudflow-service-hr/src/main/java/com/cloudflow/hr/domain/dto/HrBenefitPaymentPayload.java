package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class HrBenefitPaymentPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Long schemeId;
    private String periodMonth;
    private BigDecimal baseAmount;
    private BigDecimal companyAmount;
    private BigDecimal personalAmount;

    private List<Map<String, Object>> items;

    private String status;
    private LocalDate payDate;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
