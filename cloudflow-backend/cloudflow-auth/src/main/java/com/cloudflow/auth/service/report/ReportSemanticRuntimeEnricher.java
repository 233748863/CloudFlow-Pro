package com.cloudflow.auth.service.report;

import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import com.cloudflow.auth.report.semantic.ast.SafeMetricAstParser;
import com.cloudflow.auth.report.semantic.entity.SysReportDrillHierarchy;
import com.cloudflow.auth.report.semantic.entity.SysReportMetric;
import com.cloudflow.auth.report.semantic.entity.SysReportSemanticField;
import com.cloudflow.auth.report.semantic.mapper.SysReportDrillHierarchyMapper;
import com.cloudflow.auth.report.semantic.mapper.SysReportMetricMapper;
import com.cloudflow.auth.report.semantic.mapper.SysReportSemanticFieldMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.core.report.ReportRow;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * BI 语义层运行时增强器：将受控字段显示口径、安全计算指标（含 SAFE_DIV）与有序维度下钻路径注入真实报表查询结果。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportSemanticRuntimeEnricher {

    private final SysReportSemanticFieldMapper semanticFieldMapper;
    private final SysReportMetricMapper metricMapper;
    private final SysReportDrillHierarchyMapper hierarchyMapper;
    private final SafeMetricAstParser astParser;
    private final ObjectMapper objectMapper;

    public ReportResult enrich(ReportDataset dataset, ReportResult result) {
        if (dataset == null || result == null) {
            return result;
        }
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null || tenantId <= 0L) {
            return result;
        }
        try {
            List<ReportResult.Column> enrichedColumns = applyFieldDisplayNames(tenantId, dataset.code(), result.columns());
            List<ReportResult.ComputedMetric> computedMetrics = evaluateComputedMetrics(tenantId, dataset.code(), result);
            List<ReportResult.DrillHierarchy> drillHierarchies = loadActiveHierarchies(tenantId, dataset.code());
            return result.withSemanticEnrichment(enrichedColumns, computedMetrics, drillHierarchies);
        } catch (RuntimeException ex) {
            log.warn("BI 语义层运行时增强降级跳过: datasetCode={}, err={}", dataset.code(), ex.getMessage());
            return result;
        }
    }

    private List<ReportResult.Column> applyFieldDisplayNames(
            Long tenantId,
            String datasetCode,
            List<ReportResult.Column> originalColumns) {
        if (originalColumns == null || originalColumns.isEmpty()) {
            return originalColumns;
        }
        List<SysReportSemanticField> savedFields = semanticFieldMapper.selectByDatasetCode(tenantId, datasetCode);
        if (savedFields == null || savedFields.isEmpty()) {
            return originalColumns;
        }
        Map<String, SysReportSemanticField> byCode = new LinkedHashMap<>();
        for (SysReportSemanticField field : savedFields) {
            if (field != null && StringUtils.hasText(field.getColumnCode())) {
                byCode.put(field.getColumnCode().trim().toUpperCase(Locale.ROOT), field);
            }
        }
        List<ReportResult.Column> enriched = new ArrayList<>(originalColumns.size());
        for (ReportResult.Column col : originalColumns) {
            SysReportSemanticField semantic = col.field() == null
                    ? null
                    : byCode.get(col.field().trim().toUpperCase(Locale.ROOT));
            if (semantic != null && StringUtils.hasText(semantic.getDisplayName())) {
                enriched.add(new ReportResult.Column(
                        col.key(),
                        col.field(),
                        semantic.getDisplayName().trim(),
                        col.aggregate(),
                        col.unit()));
            } else {
                enriched.add(col);
            }
        }
        return enriched;
    }

    List<ReportResult.ComputedMetric> evaluateComputedMetrics(
            Long tenantId,
            String datasetCode,
            ReportResult result) {
        List<SysReportMetric> savedMetrics = metricMapper.selectByDatasetCode(tenantId, datasetCode);
        if (savedMetrics == null || savedMetrics.isEmpty()) {
            return List.of();
        }
        Map<String, BigDecimal> aggregated = aggregateMeasureValues(result);
        Set<String> availableFields = collectAvailableFields(result);
        if (availableFields.isEmpty()) {
            return List.of();
        }

        List<ReportResult.ComputedMetric> computed = new ArrayList<>();
        for (SysReportMetric metric : savedMetrics) {
            if (metric == null || !"ACTIVE".equalsIgnoreCase(metric.getStatus()) || !StringUtils.hasText(metric.getExprAstJson())) {
                continue;
            }
            try {
                MetricExprNode ast = objectMapper.readValue(metric.getExprAstJson(), MetricExprNode.class);
                Set<String> referenced = new LinkedHashSet<>();
                collectAstReferencedFields(ast, referenced);
                if (referenced.isEmpty() || !availableFields.containsAll(referenced)) {
                    continue;
                }
                BigDecimal evaluated = astParser.evaluate(ast, aggregated);
                String formatted = evaluated == null
                        ? "0"
                        : evaluated.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
                computed.add(new ReportResult.ComputedMetric(
                        metric.getMetricCode(),
                        metric.getMetricName(),
                        metric.getExprDisplay(),
                        metric.getFormatPattern(),
                        formatted));
            } catch (Exception ex) {
                log.debug("跳过无法求值的计算指标: metricCode={}, err={}", metric.getMetricCode(), ex.getMessage());
            }
        }
        return computed;
    }

    private List<ReportResult.DrillHierarchy> loadActiveHierarchies(Long tenantId, String datasetCode) {
        List<SysReportDrillHierarchy> rows = hierarchyMapper.selectByDatasetCode(tenantId, datasetCode);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<ReportResult.DrillHierarchy> hierarchies = new ArrayList<>();
        for (SysReportDrillHierarchy row : rows) {
            if (row == null || !"ACTIVE".equalsIgnoreCase(row.getStatus()) || !StringUtils.hasText(row.getLevelColumnsJson())) {
                continue;
            }
            try {
                List<String> levels = objectMapper.readValue(row.getLevelColumnsJson(), new TypeReference<List<String>>() { });
                if (levels != null && levels.size() >= 2) {
                    hierarchies.add(new ReportResult.DrillHierarchy(row.getHierarchyId(), row.getHierarchyName(), List.copyOf(levels)));
                }
            } catch (Exception ex) {
                log.debug("跳过解析失败的下钻路径: hierarchyId={}", row.getHierarchyId());
            }
        }
        return hierarchies;
    }

    private Map<String, BigDecimal> aggregateMeasureValues(ReportResult result) {
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        List<ReportResult.Column> cols = result.columns() == null ? List.of() : result.columns();
        List<ReportRow> rows = result.rows() == null ? List.of() : result.rows();
        for (ReportResult.Column col : cols) {
            if (col == null || col.key() == null || !col.key().startsWith("measure") || !StringUtils.hasText(col.field())) {
                continue;
            }
            String fieldUpper = col.field().trim().toUpperCase(Locale.ROOT);
            String aggUpper = col.aggregate() == null ? "SUM" : col.aggregate().trim().toUpperCase(Locale.ROOT);
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal min = null;
            BigDecimal max = null;
            int nonNullCount = 0;
            for (ReportRow row : rows) {
                BigDecimal val = extractMeasure(row, col.key());
                if (val == null) {
                    continue;
                }
                sum = sum.add(val);
                min = min == null ? val : min.min(val);
                max = max == null ? val : max.max(val);
                nonNullCount++;
            }
            BigDecimal avg = nonNullCount == 0
                    ? BigDecimal.ZERO
                    : sum.divide(BigDecimal.valueOf(nonNullCount), 6, RoundingMode.HALF_UP);
            BigDecimal primary = switch (aggUpper) {
                case "AVG" -> avg;
                case "MIN" -> min == null ? BigDecimal.ZERO : min;
                case "MAX" -> max == null ? BigDecimal.ZERO : max;
                default -> sum;
            };
            values.put(aggUpper + "(" + fieldUpper + ")", primary);
            values.putIfAbsent("SUM(" + fieldUpper + ")", sum);
            values.putIfAbsent("AVG(" + fieldUpper + ")", avg);
            values.putIfAbsent("COUNT(" + fieldUpper + ")", BigDecimal.valueOf(nonNullCount));
            values.putIfAbsent("MAX(" + fieldUpper + ")", max == null ? BigDecimal.ZERO : max);
            values.putIfAbsent("MIN(" + fieldUpper + ")", min == null ? BigDecimal.ZERO : min);
            values.putIfAbsent(fieldUpper, primary);
        }
        return values;
    }

    private Set<String> collectAvailableFields(ReportResult result) {
        Set<String> available = new LinkedHashSet<>();
        if (result.columns() == null) {
            return available;
        }
        for (ReportResult.Column col : result.columns()) {
            if (col != null && col.key() != null && col.key().startsWith("measure") && StringUtils.hasText(col.field())) {
                available.add(col.field().trim().toUpperCase(Locale.ROOT));
            }
        }
        return available;
    }

    private static void collectAstReferencedFields(MetricExprNode node, Set<String> fields) {
        if (node == null || node.getNodeType() == null) {
            return;
        }
        String type = node.getNodeType().trim().toUpperCase(Locale.ROOT);
        if (("FIELD".equals(type) || "AGG".equals(type)) && StringUtils.hasText(node.getField())) {
            fields.add(node.getField().trim().toUpperCase(Locale.ROOT));
        }
        if (node.getLeft() != null) {
            collectAstReferencedFields(node.getLeft(), fields);
        }
        if (node.getRight() != null) {
            collectAstReferencedFields(node.getRight(), fields);
        }
        if (node.getArgs() != null) {
            for (MetricExprNode arg : node.getArgs()) {
                collectAstReferencedFields(arg, fields);
            }
        }
    }

    private static BigDecimal extractMeasure(ReportRow row, String key) {
        if (row == null || key == null) {
            return null;
        }
        return switch (key) {
            case "measure1" -> row.getMeasure1();
            case "measure2" -> row.getMeasure2();
            case "measure3" -> row.getMeasure3();
            case "measure4" -> row.getMeasure4();
            case "measure5" -> row.getMeasure5();
            default -> null;
        };
    }
}
