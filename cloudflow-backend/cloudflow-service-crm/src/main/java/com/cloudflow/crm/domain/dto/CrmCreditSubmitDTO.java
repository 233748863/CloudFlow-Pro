package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CrmCreditSubmitDTO {
    private Long creditId;
    private Long customerId;
    private BigDecimal creditLimit;
    private BigDecimal overdueThreshold;
    private String currency;
    private Integer bypassFlag;
    private String bypassReason;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate bypassExpireDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveStart;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveEnd;
    private String status;
    private String remark;
    private Integer version;
}
