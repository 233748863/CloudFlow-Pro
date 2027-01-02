package com.cloudflow.oa.service.impl;

import com.cloudflow.oa.domain.BizExpenseItem;
import com.cloudflow.oa.domain.BizPurchaseItem;
import com.cloudflow.oa.domain.vo.ExpenseItemVO;
import com.cloudflow.oa.domain.vo.PurchaseItemVO;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 按预算科目聚合单据明细金额，避免同单多行相同科目在预算台账幂等去重时被静默吞单。
 */
final class OaBudgetSubjectAggregator {

    private OaBudgetSubjectAggregator() {
    }

    record SubjectBucket(String subjectCode, String subjectName, BigDecimal amount) {
    }

    static List<SubjectBucket> aggregateExpenseItems(List<BizExpenseItem> items,
                                                     String fallbackSubjectCode,
                                                     String fallbackSubjectName,
                                                     BigDecimal fallbackTotalAmount) {
        if (items == null || items.isEmpty()) {
            return singleFallback(fallbackSubjectCode, fallbackSubjectName, fallbackTotalAmount);
        }
        List<RawLine> rawLines = new ArrayList<>(items.size());
        for (BizExpenseItem item : items) {
            if (item != null) {
                rawLines.add(new RawLine(item.getBudgetSubjectCode(), item.getBudgetSubjectName(), item.getAmount()));
            }
        }
        return aggregateRawLines(rawLines, fallbackSubjectCode, fallbackSubjectName, fallbackTotalAmount);
    }

    static List<SubjectBucket> aggregateExpenseItemVos(List<ExpenseItemVO> items,
                                                       String fallbackSubjectCode,
                                                       String fallbackSubjectName,
                                                       BigDecimal fallbackTotalAmount) {
        if (items == null || items.isEmpty()) {
            return singleFallback(fallbackSubjectCode, fallbackSubjectName, fallbackTotalAmount);
        }
        List<RawLine> rawLines = new ArrayList<>(items.size());
        for (ExpenseItemVO item : items) {
            if (item != null) {
                rawLines.add(new RawLine(item.getBudgetSubjectCode(), item.getBudgetSubjectName(), item.getAmount()));
            }
        }
        return aggregateRawLines(rawLines, fallbackSubjectCode, fallbackSubjectName, fallbackTotalAmount);
    }

    static List<SubjectBucket> aggregatePurchaseItems(List<BizPurchaseItem> items,
                                                      String fallbackSubjectCode,
                                                      String fallbackSubjectName,
                                                      BigDecimal fallbackTotalAmount) {
        if (items == null || items.isEmpty()) {
            return singleFallback(fallbackSubjectCode, fallbackSubjectName, fallbackTotalAmount);
        }
        List<RawLine> rawLines = new ArrayList<>(items.size());
        for (BizPurchaseItem item : items) {
            if (item != null) {
                rawLines.add(new RawLine(item.getBudgetSubjectCode(), item.getBudgetSubjectName(), item.getAmount()));
            }
        }
        return aggregateRawLines(rawLines, fallbackSubjectCode, fallbackSubjectName, fallbackTotalAmount);
    }

    static List<SubjectBucket> aggregatePurchase(PurchaseRequestVO purchase) {
        if (purchase == null) {
            return List.of();
        }
        List<PurchaseItemVO> items = purchase.getItems();
        if (items == null || items.isEmpty()) {
            return singleFallback(purchase.getBudgetSubjectCode(), purchase.getBudgetSubjectName(), purchase.getTotalAmount());
        }
        List<RawLine> rawLines = new ArrayList<>(items.size());
        for (PurchaseItemVO item : items) {
            if (item != null) {
                rawLines.add(new RawLine(item.getBudgetSubjectCode(), item.getBudgetSubjectName(), item.getAmount()));
            }
        }
        return aggregateRawLines(rawLines, purchase.getBudgetSubjectCode(), purchase.getBudgetSubjectName(), purchase.getTotalAmount());
    }

    private static List<SubjectBucket> singleFallback(String subjectCode, String subjectName, BigDecimal totalAmount) {
        if (!StringUtils.hasText(subjectCode) || totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }
        return List.of(new SubjectBucket(subjectCode.trim(), subjectName, totalAmount));
    }

    private static List<SubjectBucket> aggregateRawLines(List<RawLine> lines,
                                                         String fallbackSubjectCode,
                                                         String fallbackSubjectName,
                                                         BigDecimal fallbackTotalAmount) {
        String normalizedFallbackCode = StringUtils.hasText(fallbackSubjectCode) ? fallbackSubjectCode.trim() : null;
        boolean anySubjectSpecified = normalizedFallbackCode != null;
        for (RawLine line : lines) {
            if (StringUtils.hasText(line.subjectCode)) {
                anySubjectSpecified = true;
                break;
            }
        }
        if (!anySubjectSpecified) {
            return List.of();
        }

        Map<String, BigDecimal> amountByCode = new LinkedHashMap<>();
        Map<String, String> nameByCode = new LinkedHashMap<>();
        for (RawLine line : lines) {
            if (line.amount == null || line.amount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            String effectiveCode = StringUtils.hasText(line.subjectCode) ? line.subjectCode.trim() : normalizedFallbackCode;
            if (!StringUtils.hasText(effectiveCode)) {
                throw new IllegalArgumentException("同单多行明细存在未指定预算科目的行，请补全预算科目");
            }
            String effectiveName = StringUtils.hasText(line.subjectName) ? line.subjectName.trim() : fallbackSubjectName;
            amountByCode.merge(effectiveCode, line.amount, BigDecimal::add);
            if (StringUtils.hasText(effectiveName) && !nameByCode.containsKey(effectiveCode)) {
                nameByCode.put(effectiveCode, effectiveName);
            }
        }
        if (amountByCode.isEmpty()) {
            return singleFallback(normalizedFallbackCode, fallbackSubjectName, fallbackTotalAmount);
        }
        List<SubjectBucket> buckets = new ArrayList<>(amountByCode.size());
        for (Map.Entry<String, BigDecimal> entry : amountByCode.entrySet()) {
            buckets.add(new SubjectBucket(entry.getKey(), nameByCode.get(entry.getKey()), entry.getValue()));
        }
        return buckets;
    }

    private record RawLine(String subjectCode, String subjectName, BigDecimal amount) {
    }
}
