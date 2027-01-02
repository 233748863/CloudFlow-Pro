package com.cloudflow.hr.service;

import com.cloudflow.hr.domain.entity.HrBankCard;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBankCardMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.cloudflow.hr.service.HrRuleSupport.flag;
import static com.cloudflow.hr.service.HrRuleSupport.tenantId;

/**
 * 薪资批次银行代发报盘与自然人电子税务局个税申报导出服务。
 */
@Service
@RequiredArgsConstructor
public class HrPayrollExportService {

    private final HrPayrollBatchMapper batchMapper;
    private final HrSalarySlipMapper slipMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrBankCardMapper bankCardMapper;

    public byte[] exportBankTransferCsv(Long batchId) {
        HrPayrollBatch batch = requireBatch(batchId);
        List<HrSalarySlip> slips = slipMapper.selectActiveByBatchId(tenantId(), batchId);
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("批次号,发薪月份,员工工号,员工姓名,开户行,支行,银行账号,户名,实发金额,币种,备注\n");
        for (HrSalarySlip slip : slips) {
            HrEmployee emp = employeeMapper.selectById(slip.getEmployeeId());
            HrBankCard card = resolvePrimaryCard(slip.getEmployeeId());
            csv.append(escapeCsv(batch.getBatchNo())).append(',')
                    .append(escapeCsv(slip.getPeriodMonth())).append(',')
                    .append(escapeCsv(emp == null ? "" : emp.getEmployeeNo())).append(',')
                    .append(escapeCsv(emp == null ? String.valueOf(slip.getEmployeeId()) : emp.getName())).append(',')
                    .append(escapeCsv(card == null ? "缺失银行卡" : card.getBankName())).append(',')
                    .append(escapeCsv(card == null ? "" : card.getBankBranch())).append(',')
                    .append(escapeCsv(card == null ? "" : card.getAccountNo())).append(',')
                    .append(escapeCsv(card == null ? (emp == null ? "" : emp.getName()) : card.getAccountHolder())).append(',')
                    .append(formatMoney(slip.getNetTotal())).append(',')
                    .append("CNY").append(',')
                    .append(escapeCsv(slip.getPeriodMonth() + "工资代发")).append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportTaxDeclarationCsv(Long batchId) {
        HrPayrollBatch batch = requireBatch(batchId);
        List<HrSalarySlip> slips = slipMapper.selectActiveByBatchId(tenantId(), batchId);
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("批次号,所得期间,员工工号,员工姓名,本期收入,免税所得,社保公积金个人扣除,专项附加扣除,累计应纳税所得额,累计应纳税额,本期应扣缴个税,实发工资\n");
        for (HrSalarySlip slip : slips) {
            HrEmployee emp = employeeMapper.selectById(slip.getEmployeeId());
            Map<String, Object> taxSnapshot = findTaxSnapshot(slip);
            BigDecimal nonTaxable = HrPayrollCalculationService.decimal(taxSnapshot.get("nonTaxableIncome"));
            BigDecimal specialTotal = sumSpecialDeductions(taxSnapshot.get("specialDeductions"));
            csv.append(escapeCsv(batch.getBatchNo())).append(',')
                    .append(escapeCsv(slip.getPeriodMonth())).append(',')
                    .append(escapeCsv(emp == null ? "" : emp.getEmployeeNo())).append(',')
                    .append(escapeCsv(emp == null ? String.valueOf(slip.getEmployeeId()) : emp.getName())).append(',')
                    .append(formatMoney(slip.getGrossTotal())).append(',')
                    .append(formatMoney(nonTaxable)).append(',')
                    .append(formatMoney(slip.getBenefitAmount())).append(',')
                    .append(formatMoney(specialTotal)).append(',')
                    .append(formatMoney(slip.getCumulativeTaxableIncome())).append(',')
                    .append(formatMoney(slip.getCumulativeTaxPayable())).append(',')
                    .append(formatMoney(slip.getCurrentTax() != null ? slip.getCurrentTax() : slip.getTaxAmount())).append(',')
                    .append(formatMoney(slip.getNetTotal())).append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private HrPayrollBatch requireBatch(Long batchId) {
        HrPayrollBatch batch = batchId == null ? null : batchMapper.selectById(batchId);
        if (batch == null || flag(batch.getDeleted()) || !Objects.equals(batch.getTenantId(), tenantId())) {
            throw new HrBusinessException("BATCH_NOT_FOUND", "薪资批次不存在");
        }
        return batch;
    }

    private HrBankCard resolvePrimaryCard(Long employeeId) {
        List<HrBankCard> cards = bankCardMapper.selectByEmployee(tenantId(), employeeId);
        if (cards == null || cards.isEmpty()) {
            return null;
        }
        for (HrBankCard card : cards) {
            if (Boolean.TRUE.equals(card.getIsPrimary()) && !"INACTIVE".equalsIgnoreCase(card.getStatus())) {
                return card;
            }
        }
        return cards.get(0);
    }

    private static Map<String, Object> findTaxSnapshot(HrSalarySlip slip) {
        if (slip == null || slip.getComponents() == null) {
            return Map.of();
        }
        for (Map<String, Object> row : slip.getComponents()) {
            if ("TAX_SNAPSHOT".equals(row.get("type"))) {
                return row;
            }
        }
        return Map.of();
    }

    private static BigDecimal sumSpecialDeductions(Object raw) {
        if (!(raw instanceof Map<?, ?> map)) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Object value : map.values()) {
            total = total.add(HrPayrollCalculationService.decimal(value));
        }
        return total;
    }

    private static String formatMoney(BigDecimal value) {
        return value == null ? "0.00" : value.toPlainString();
    }

    private static String escapeCsv(String raw) {
        if (raw == null) {
            return "";
        }
        String sanitized = raw.replace("\r", " ").replace("\n", " ");
        if (sanitized.startsWith("=") || sanitized.startsWith("+") || sanitized.startsWith("-") || sanitized.startsWith("@")) {
            sanitized = "'" + sanitized;
        }
        if (sanitized.contains(",") || sanitized.contains("\"")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }
}
