package com.cloudflow.hr.payrollaudit.service;

import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.payrollaudit.vo.PayrollAttributionLineVO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 100% 财务守恒的确定性发薪环比差额归因拆解器（纯数学运算，零 AI）。
 * 强制保证所有归因分项的 netImpact 之和严格等于 netDelta（currNet - prevNet），误差恒为 0.00。
 */
public final class PayrollAttributionCalculator {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final Set<String> SNAPSHOT_TYPES = Set.of("TAX_SNAPSHOT", "PAYROLL_BASIS", "BENEFIT_SNAPSHOT");
    private static final Set<String> VARIABLE_SOURCE_BIZ_TYPES = Set.of("HR_OVERTIME", "CRM_COMMISSION", "HR_REFERRAL");
    private static final List<String> VARIABLE_NAME_KEYWORDS = List.of(
            "奖金", "提成", "加班", "绩效", "补贴", "津贴", "补发", "奖励", "推荐", "折现"
    );

    private PayrollAttributionCalculator() {
    }

    public static PayrollSlipAmountBreakdown extractBreakdown(HrSalarySlip slip) {
        if (slip == null) {
            return PayrollSlipAmountBreakdown.zero();
        }
        BigDecimal grossTotal = scale2(slip.getGrossTotal());
        BigDecimal netTotal = scale2(slip.getNetTotal());
        BigDecimal variableEarning = ZERO;
        BigDecimal compBenefit = ZERO;
        BigDecimal compTax = ZERO;
        BigDecimal attendanceLeaveDeduct = ZERO;
        BigDecimal advanceDeduct = ZERO;
        BigDecimal explicitOtherDeduct = ZERO;

        List<Map<String, Object>> components = slip.getComponents();
        if (components != null) {
            for (Map<String, Object> row : components) {
                if (row == null || row.isEmpty()) {
                    continue;
                }
                String type = stringVal(row.get("type"));
                if (SNAPSHOT_TYPES.contains(type.toUpperCase())) {
                    continue;
                }
                String kind = stringVal(row.get("kind"));
                String name = stringVal(row.get("name"));
                String sourceType = stringVal(row.get("sourceType"));
                String sourceBizType = stringVal(row.get("sourceBizType"));
                BigDecimal amount = decimalVal(row.get("amount"));

                boolean isEarning = "EARNING".equalsIgnoreCase(type) || "EARNING".equalsIgnoreCase(kind);
                boolean isDeduction = "DEDUCTION".equalsIgnoreCase(type) || "DEDUCTION".equalsIgnoreCase(kind);

                if (isEarning) {
                    if (isVariableEarning(sourceType, sourceBizType, name)) {
                        variableEarning = scale2(variableEarning.add(amount));
                    }
                } else if (isDeduction) {
                    if (isAdvanceDeduction(sourceBizType, name)) {
                        advanceDeduct = scale2(advanceDeduct.add(amount));
                    } else if (isTaxDeduction(name)) {
                        compTax = scale2(compTax.add(amount));
                    } else if (isBenefitDeduction(name)) {
                        compBenefit = scale2(compBenefit.add(amount));
                    } else if (isAttendanceLeaveDeduction(name)) {
                        attendanceLeaveDeduct = scale2(attendanceLeaveDeduct.add(amount));
                    } else {
                        explicitOtherDeduct = scale2(explicitOtherDeduct.add(amount));
                    }
                }
            }
        }

        BigDecimal benefitPersonal = resolveBenefit(slip, compBenefit);
        BigDecimal personalTax = resolveTax(slip, compTax);
        BigDecimal baseGross = scale2(grossTotal.subtract(variableEarning));
        BigDecimal deductionTotal = slip.getDeductionTotal() != null
                ? scale2(slip.getDeductionTotal())
                : scale2(grossTotal.subtract(netTotal));

        BigDecimal knownDeduct = scale2(benefitPersonal
                .add(personalTax)
                .add(attendanceLeaveDeduct)
                .add(advanceDeduct));
        BigDecimal residualDeduct = scale2(deductionTotal.subtract(knownDeduct));

        BigDecimal otherDeduct;
        if (explicitOtherDeduct.compareTo(ZERO) != 0) {
            otherDeduct = explicitOtherDeduct;
        } else if (residualDeduct.compareTo(ZERO) > 0) {
            otherDeduct = residualDeduct;
        } else {
            otherDeduct = ZERO;
        }

        return new PayrollSlipAmountBreakdown(
                grossTotal,
                baseGross,
                variableEarning,
                benefitPersonal,
                personalTax,
                attendanceLeaveDeduct,
                advanceDeduct,
                otherDeduct,
                deductionTotal,
                netTotal
        );
    }

    public static List<PayrollAttributionLineVO> buildAttributions(HrSalarySlip prevSlip, HrSalarySlip currSlip) {
        PayrollSlipAmountBreakdown prev = extractBreakdown(prevSlip);
        PayrollSlipAmountBreakdown curr = extractBreakdown(currSlip);
        BigDecimal netDelta = scale2(curr.getNetTotal().subtract(prev.getNetTotal()));

        List<PayrollAttributionLineVO> lines = new ArrayList<>();

        // 1. 基础应发变动（收入类：本期 - 上期）
        lines.add(earningLine(
                "BASE_GROSS",
                "基础应发变动",
                prev.getBaseGross(),
                curr.getBaseGross()
        ));

        // 2. 绩效/加班/提成等浮动应发变动（收入类：非零时展示）
        if (isNonZero(prev.getVariableEarning()) || isNonZero(curr.getVariableEarning())) {
            lines.add(earningLine(
                    "VARIABLE_EARNING",
                    "加班/提成/奖金变动",
                    prev.getVariableEarning(),
                    curr.getVariableEarning()
            ));
        }

        // 3. 社保公积金个人扣款差（扣款类：-(本期 - 上期) = 上期 - 本期）
        lines.add(deductionLine(
                "BENEFIT_PERSONAL",
                "社保公积金个人扣款差",
                prev.getBenefitPersonal(),
                curr.getBenefitPersonal()
        ));

        // 4. 累计预扣个税差（扣款类：-(本期 - 上期) = 上期 - 本期）
        lines.add(deductionLine(
                "PERSONAL_TAX",
                "累计预扣个税差",
                prev.getPersonalTax(),
                curr.getPersonalTax()
        ));

        // 5. 考勤与无薪假扣款差（扣款类：非零时展示）
        if (isNonZero(prev.getAttendanceLeaveDeduct()) || isNonZero(curr.getAttendanceLeaveDeduct())) {
            lines.add(deductionLine(
                    "ATTENDANCE_LEAVE",
                    "考勤与无薪假扣款差",
                    prev.getAttendanceLeaveDeduct(),
                    curr.getAttendanceLeaveDeduct()
            ));
        }

        // 6. 员工借款工资抵扣差（扣款类：非零时展示）
        if (isNonZero(prev.getAdvanceDeduct()) || isNonZero(curr.getAdvanceDeduct())) {
            lines.add(deductionLine(
                    "ADVANCE_DEDUCT",
                    "员工借款抵扣差",
                    prev.getAdvanceDeduct(),
                    curr.getAdvanceDeduct()
            ));
        }

        // 7. 其他扣款变动（扣款类：非零时展示）
        if (isNonZero(prev.getOtherDeduct()) || isNonZero(curr.getOtherDeduct())) {
            lines.add(deductionLine(
                    "OTHER_DEDUCT",
                    "其他扣款差",
                    prev.getOtherDeduct(),
                    curr.getOtherDeduct()
            ));
        }

        // 8. 尾差平衡项（严格确保 Σ netImpact === netDelta，误差 0.00）
        BigDecimal runningSum = sumNetImpacts(lines);
        BigDecimal tail = scale2(netDelta.subtract(runningSum));
        if (isNonZero(tail)) {
            PayrollAttributionLineVO tailLine = new PayrollAttributionLineVO();
            tailLine.setItemKey("BALANCE_TAIL");
            tailLine.setItemName("尾差平衡项");
            tailLine.setPrevAmount(ZERO);
            tailLine.setCurrAmount(ZERO);
            tailLine.setNetImpact(tail);
            tailLine.setDirection(resolveDirection(tail));
            tailLine.setFormulaNote("实发总差额(" + netDelta.toPlainString()
                    + ") - 分项小计(" + runningSum.toPlainString() + ")");
            lines.add(tailLine);
        }

        return lines;
    }

    public static BigDecimal sumNetImpacts(List<PayrollAttributionLineVO> lines) {
        BigDecimal sum = ZERO;
        if (lines == null) {
            return sum;
        }
        for (PayrollAttributionLineVO line : lines) {
            if (line != null && line.getNetImpact() != null) {
                sum = scale2(sum.add(line.getNetImpact()));
            }
        }
        return sum;
    }

    public static BigDecimal scale2(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static PayrollAttributionLineVO earningLine(String key, String name, BigDecimal prev, BigDecimal curr) {
        BigDecimal p = scale2(prev);
        BigDecimal c = scale2(curr);
        BigDecimal impact = scale2(c.subtract(p));
        PayrollAttributionLineVO line = new PayrollAttributionLineVO();
        line.setItemKey(key);
        line.setItemName(name);
        line.setPrevAmount(p);
        line.setCurrAmount(c);
        line.setNetImpact(impact);
        line.setDirection(resolveDirection(impact));
        line.setFormulaNote("本期 " + c.toPlainString() + " - 上期 " + p.toPlainString());
        return line;
    }

    private static PayrollAttributionLineVO deductionLine(String key, String name, BigDecimal prev, BigDecimal curr) {
        BigDecimal p = scale2(prev);
        BigDecimal c = scale2(curr);
        BigDecimal impact = scale2(p.subtract(c));
        PayrollAttributionLineVO line = new PayrollAttributionLineVO();
        line.setItemKey(key);
        line.setItemName(name);
        line.setPrevAmount(p);
        line.setCurrAmount(c);
        line.setNetImpact(impact);
        line.setDirection(resolveDirection(impact));
        line.setFormulaNote("-(本期 " + c.toPlainString() + " - 上期 " + p.toPlainString() + ")");
        return line;
    }

    private static String resolveDirection(BigDecimal impact) {
        int sign = impact.compareTo(BigDecimal.ZERO);
        if (sign > 0) {
            return "INCREASE";
        }
        if (sign < 0) {
            return "DECREASE";
        }
        return "NEUTRAL";
    }

    private static BigDecimal resolveBenefit(HrSalarySlip slip, BigDecimal compBenefit) {
        BigDecimal fieldVal = scale2(slip.getBenefitAmount());
        if (isNonZero(fieldVal)) {
            return fieldVal;
        }
        return scale2(compBenefit);
    }

    private static BigDecimal resolveTax(HrSalarySlip slip, BigDecimal compTax) {
        BigDecimal taxVal = scale2(slip.getTaxAmount());
        if (isNonZero(taxVal)) {
            return taxVal;
        }
        BigDecimal currentTaxVal = scale2(slip.getCurrentTax());
        if (isNonZero(currentTaxVal)) {
            return currentTaxVal;
        }
        return scale2(compTax);
    }

    private static boolean isVariableEarning(String sourceType, String sourceBizType, String name) {
        if ("COMPENSATION_CHANGE".equalsIgnoreCase(sourceType)) {
            return true;
        }
        if (VARIABLE_SOURCE_BIZ_TYPES.contains(sourceBizType.toUpperCase())) {
            return true;
        }
        if ("EMPLOYEE_COMPENSATION".equalsIgnoreCase(sourceType)
                || "PAYROLL_PRORATION_ADJUSTMENT".equalsIgnoreCase(sourceType)) {
            return false;
        }
        if ("LEAVE_ENCASHMENT".equalsIgnoreCase(name)) {
            return true;
        }
        for (String keyword : VARIABLE_NAME_KEYWORDS) {
            if (name.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAdvanceDeduction(String sourceBizType, String name) {
        return "HR_ADVANCE".equalsIgnoreCase(sourceBizType)
                || "HR_ADVANCE_REVERSAL".equalsIgnoreCase(sourceBizType)
                || name.contains("借款");
    }

    private static boolean isTaxDeduction(String name) {
        return name.contains("个人所得税") || name.contains("个税");
    }

    private static boolean isBenefitDeduction(String name) {
        return name.contains("社保") || name.contains("公积金");
    }

    private static boolean isAttendanceLeaveDeduction(String name) {
        return name.contains("考勤") || name.contains("无薪") || name.contains("带薪假")
                || name.contains("请假") || name.contains("缺勤") || name.contains("迟到") || name.contains("早退");
    }

    private static boolean isNonZero(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) != 0;
    }

    private static String stringVal(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static BigDecimal decimalVal(Object value) {
        if (value == null) {
            return ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return scale2(decimal);
        }
        try {
            return scale2(new BigDecimal(String.valueOf(value).trim()));
        } catch (NumberFormatException ignored) {
            return ZERO;
        }
    }
}
