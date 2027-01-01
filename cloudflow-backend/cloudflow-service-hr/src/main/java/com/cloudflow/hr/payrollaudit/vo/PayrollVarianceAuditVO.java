package com.cloudflow.hr.payrollaudit.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 发薪前环比差异审计门禁总览 VO。
 */
@Data
@Schema(name = "PayrollVarianceAuditVO", description = "发薪前环比差异审计门禁总览 VO")
public class PayrollVarianceAuditVO {

    private Long auditId;
    private Long batchId;
    private String batchNo;
    private String batchStatus;
    private Long baselineBatchId;
    private String baselineBatchNo;
    private BigDecimal warnPctThreshold;
    private BigDecimal warnAbsThreshold;
    private Integer blockerCount;
    private Integer warningCount;
    private Integer confirmedWarningCount;
    private Integer unconfirmedWarningCount;
    private Integer infoCount;
    private Integer totalEmployeeCount;
    private BigDecimal prevTotalGross;
    private BigDecimal currTotalGross;
    private BigDecimal totalGrossDelta;
    private BigDecimal prevTotalNet;
    private BigDecimal currTotalNet;
    private BigDecimal totalNetDelta;
    private BigDecimal totalNetDeltaPct;
    private String auditStatus;
    private Boolean canSubmit;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditedTime;
    private List<PayrollVarianceItemVO> items;
}
