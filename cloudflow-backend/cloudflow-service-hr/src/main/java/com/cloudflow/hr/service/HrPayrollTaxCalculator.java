package com.cloudflow.hr.service;

import com.cloudflow.hr.exception.HrBusinessException;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import static com.cloudflow.hr.service.HrRuleSupport.amount;

public final class HrPayrollTaxCalculator {
    // 正式居民工资税表由种子提供，适用税表仍须经管理员或财务启用。
    public static final String PENDING_RATE_MESSAGE = "请先配置完整税率档位并由管理员或财务启用适用税率表";

    private HrPayrollTaxCalculator() {}

    public static TaxResult calculate(BigDecimal previousRawIncome, BigDecimal previousDeduction,
            BigDecimal previousPaid, BigDecimal currentRawIncome, BigDecimal currentDeduction, List<Bracket> brackets) {
        List<Bracket> ordered = validate(brackets);
        BigDecimal taxable = amount(previousRawIncome.add(currentRawIncome).max(BigDecimal.ZERO));
        Bracket bracket = ordered.stream().filter(item -> taxable.compareTo(item.from()) >= 0
                && (item.to() == null || taxable.compareTo(item.to()) <= 0)).findFirst()
                .orElseThrow(() -> new HrBusinessException("TAX_BRACKET_MISSING", "累计应税所得未匹配到税率档"));
        BigDecimal payable = amount(taxable.multiply(bracket.rate()).subtract(bracket.quickDeduction()).max(BigDecimal.ZERO));
        // 已定决策：本期税额为负按0处理，不退税，年度汇算清缴另行处理，需财务复核。
        BigDecimal currentTax = amount(payable.subtract(previousPaid).max(BigDecimal.ZERO));
        return new TaxResult(taxable, amount(previousDeduction.add(currentDeduction)), payable, amount(previousPaid), currentTax, bracket);
    }

    public static List<Bracket> validate(List<Bracket> brackets) {
        if (brackets == null || brackets.isEmpty()) throw new HrBusinessException("TAX_TABLE_PENDING", PENDING_RATE_MESSAGE);
        if (brackets.stream().anyMatch(item -> item == null || item.from() == null || item.rate() == null || item.quickDeduction() == null)) {
            throw new HrBusinessException("INVALID_TAX_TABLE", "税率档下限、税率及速算扣除数不能为空");
        }
        List<Bracket> ordered = brackets.stream().sorted(Comparator.comparing(Bracket::from)).toList();
        BigDecimal expectedFrom = BigDecimal.ZERO;
        for (int index = 0; index < ordered.size(); index++) {
            Bracket bracket = ordered.get(index);
            if (expectedFrom == null || expectedFrom.compareTo(bracket.from()) != 0 || bracket.rate().signum() < 0
                    || bracket.rate().compareTo(BigDecimal.ONE) > 0 || bracket.quickDeduction().signum() < 0
                    || bracket.to() != null && bracket.to().compareTo(bracket.from()) <= 0) {
                throw new HrBusinessException("INVALID_TAX_TABLE", "税率档须从0连续覆盖，税率须在0至1之间，速算扣除数不可为负");
            }
            expectedFrom = bracket.to();
        }
        if (expectedFrom != null) throw new HrBusinessException("INVALID_TAX_TABLE", "末档税率不可设置收入上限");
        return ordered;
    }

    public record Bracket(BigDecimal from, BigDecimal to, BigDecimal rate, BigDecimal quickDeduction) {}
    public record TaxResult(BigDecimal cumulativeTaxableIncome, BigDecimal cumulativeDeduction,
            BigDecimal cumulativeTaxPayable, BigDecimal cumulativeTaxPaid, BigDecimal currentTax, Bracket bracket) {}
    public record AnnualBonusTaxResult(BigDecimal bonusAmount, BigDecimal monthlyAverage,
            BigDecimal applicableRate, BigDecimal quickDeduction, BigDecimal separateTax, BigDecimal netBonus) {}

    /**
     * 全年一次性奖金单独计税（财税[2018]164号 / 财政部税务总局公告2023年第30号）：
     * 以奖金总额除以 12 找适用按月换算后的综合所得税率表，税额 = 奖金 × 适用税率 - 速算扣除数。
     */
    public static AnnualBonusTaxResult calculateAnnualBonusTax(BigDecimal bonusAmount) {
        if (bonusAmount == null || bonusAmount.signum() <= 0) {
            BigDecimal zero = amount(BigDecimal.ZERO);
            return new AnnualBonusTaxResult(zero, zero, BigDecimal.ZERO, zero, zero, zero);
        }
        BigDecimal bonus = amount(bonusAmount);
        BigDecimal monthlyAvg = bonus.divide(BigDecimal.valueOf(12), 4, java.math.RoundingMode.HALF_UP);
        BigDecimal rate;
        BigDecimal quick;
        if (monthlyAvg.compareTo(new BigDecimal("3000")) <= 0) {
            rate = new BigDecimal("0.03");
            quick = BigDecimal.ZERO;
        } else if (monthlyAvg.compareTo(new BigDecimal("12000")) <= 0) {
            rate = new BigDecimal("0.10");
            quick = new BigDecimal("210");
        } else if (monthlyAvg.compareTo(new BigDecimal("25000")) <= 0) {
            rate = new BigDecimal("0.20");
            quick = new BigDecimal("1410");
        } else if (monthlyAvg.compareTo(new BigDecimal("35000")) <= 0) {
            rate = new BigDecimal("0.25");
            quick = new BigDecimal("2660");
        } else if (monthlyAvg.compareTo(new BigDecimal("55000")) <= 0) {
            rate = new BigDecimal("0.30");
            quick = new BigDecimal("4410");
        } else if (monthlyAvg.compareTo(new BigDecimal("80000")) <= 0) {
            rate = new BigDecimal("0.35");
            quick = new BigDecimal("7160");
        } else {
            rate = new BigDecimal("0.45");
            quick = new BigDecimal("15160");
        }
        BigDecimal tax = amount(bonus.multiply(rate).subtract(quick).max(BigDecimal.ZERO));
        BigDecimal net = amount(bonus.subtract(tax));
        return new AnnualBonusTaxResult(bonus, amount(monthlyAvg), rate, amount(quick), tax, net);
    }
}
