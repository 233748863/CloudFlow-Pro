package com.cloudflow.hr.payrollaudit.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 逐人发薪环比差异审计与确定性归因明细 VO。
 */
@Data
@Schema(name = "PayrollVarianceItemVO", description = "发薪前逐人环比差异与归因明细 VO")
public class PayrollVarianceItemVO {

    private Long itemId;
    private Long auditId;
    private Long batchId;
    private Long employeeId;
    private String employeeName;
    private String deptName;
    private Long salarySlipId;
    private Long prevSalarySlipId;
    private String changeCategory;
    private String severity;
    private String reasonSummary;
    private BigDecimal prevGross;
    private BigDecimal currGross;
    private BigDecimal grossDelta;
    private BigDecimal prevTax;
    private BigDecimal currTax;
    private BigDecimal taxDelta;
    private BigDecimal prevNet;
    private BigDecimal currNet;
    private BigDecimal netDelta;
    private BigDecimal netDeltaPct;
    private List<PayrollAttributionLineVO> attributions;
    private BigDecimal attributionSum;
    private Boolean balanced;
    private Boolean confirmed;
    private String confirmRemark;
    private String confirmedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmedTime;
}
