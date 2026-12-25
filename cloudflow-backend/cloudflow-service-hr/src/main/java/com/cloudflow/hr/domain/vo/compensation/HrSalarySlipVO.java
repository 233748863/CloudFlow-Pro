package com.cloudflow.hr.domain.vo.compensation;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Schema(name = "HrSalarySlipVO", description = "工资单 VO")
public class HrSalarySlipVO {

    private Long id;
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
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate payDate;
    private String status;
    private Boolean employeeConfirmed;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmedTime;
    private String digestSha256;
    private Long reservedSettlementId;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
