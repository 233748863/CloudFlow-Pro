package com.cloudflow.hr.payrollaudit.service;

import lombok.Getter;

import java.math.BigDecimal;

/**
 * 单张工资单的确定性金额拆解模型（零 AI，全量 BigDecimal 两位精度）。
 */
@Getter
public class PayrollSlipAmountBreakdown {

    private final BigDecimal grossTotal;
    private final BigDecimal baseGross;
    private final BigDecimal variableEarning;
    private final BigDecimal benefitPersonal;
    private final BigDecimal personalTax;
    private final BigDecimal attendanceLeaveDeduct;
    private final BigDecimal advanceDeduct;
    private final BigDecimal otherDeduct;
    private final BigDecimal deductionTotal;
    private final BigDecimal netTotal;

    public PayrollSlipAmountBreakdown(BigDecimal grossTotal,
                                      BigDecimal baseGross,
                                      BigDecimal variableEarning,
                                      BigDecimal benefitPersonal,
                                      BigDecimal personalTax,
                                      BigDecimal attendanceLeaveDeduct,
                                      BigDecimal advanceDeduct,
                                      BigDecimal otherDeduct,
                                      BigDecimal deductionTotal,
                                      BigDecimal netTotal) {
        this.grossTotal = grossTotal;
        this.baseGross = baseGross;
        this.variableEarning = variableEarning;
        this.benefitPersonal = benefitPersonal;
        this.personalTax = personalTax;
        this.attendanceLeaveDeduct = attendanceLeaveDeduct;
        this.advanceDeduct = advanceDeduct;
        this.otherDeduct = otherDeduct;
        this.deductionTotal = deductionTotal;
        this.netTotal = netTotal;
    }

    public static PayrollSlipAmountBreakdown zero() {
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        return new PayrollSlipAmountBreakdown(zero, zero, zero, zero, zero, zero, zero, zero, zero, zero);
    }
}
