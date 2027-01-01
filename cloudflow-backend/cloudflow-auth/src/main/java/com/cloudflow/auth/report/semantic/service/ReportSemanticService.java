package com.cloudflow.auth.report.semantic.service;

import com.cloudflow.auth.domain.report.SysReportDataset;
import com.cloudflow.auth.mapper.report.SysReportDatasetMapper;
import com.cloudflow.auth.report.semantic.ast.CompiledMetricExpr;
import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import com.cloudflow.auth.report.semantic.ast.SafeMetricAstParser;
import com.cloudflow.auth.report.semantic.dto.ReportDrillHierarchySaveDTO;
import com.cloudflow.auth.report.semantic.dto.ReportMetricSaveDTO;
import com.cloudflow.auth.report.semantic.dto.ReportMetricValidateDTO;
import com.cloudflow.auth.report.semantic.dto.ReportSemanticFieldSaveDTO;
import com.cloudflow.auth.report.semantic.dto.ReportSemanticFieldsBatchDTO;
import com.cloudflow.auth.report.semantic.entity.SysReportDrillHierarchy;
import com.cloudflow.auth.report.semantic.entity.SysReportMetric;
import com.cloudflow.auth.report.semantic.entity.SysReportSemanticField;
import com.cloudflow.auth.report.semantic.mapper.SysReportDrillHierarchyMapper;
import com.cloudflow.auth.report.semantic.mapper.SysReportMetricMapper;
import com.cloudflow.auth.report.semantic.mapper.SysReportSemanticFieldMapper;
import com.cloudflow.auth.report.semantic.vo.ReportDrillHierarchyVO;
import com.cloudflow.auth.report.semantic.vo.ReportMetricVO;
import com.cloudflow.auth.report.semantic.vo.ReportMetricValidateVO;
import com.cloudflow.auth.report.semantic.vo.ReportSemanticFieldVO;
import com.cloudflow.auth.report.semantic.vo.ReportSemanticOverviewVO;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportRegistry;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * BI 受控语义指标层治理服务（V2-BI-01）。
 * 管理白名单数据集的字段语义元数据、零自由 SQL 安全计算指标与有序维度下钻层级。
 */
@Service
@RequiredArgsConstructor
public class ReportSemanticService {

    private static final Set<String> ALLOWED_SEMANTIC_TYPES = Set.of(
            "DIMENSION", "TIME", "MEASURE_RAW", "ORG_DEPT", "ORG_USER", "DICT"
    );
    private static final Set<String> ALLOWED_FORMAT_PATTERNS = Set.of(
            "NONE", "CURRENCY_CNY", "PERCENT_2", "INTEGER", "HOURS", "NUMBER_2"
    );
    private static final Set<String> ALLOWED_TIME_GRAINS = Set.of(
            "YEAR", "QUARTER", "MONTH", "WEEK", "DAY"
    );
    private static final List<String> ALLOWED_FUNCTIONS_LIST = List.of(
            "SUM", "AVG", "COUNT", "COUNT_DISTINCT", "MAX", "MIN", "SAFE_DIV"
    );

    private final SysReportDatasetMapper datasetMapper;
    private final SysReportSemanticFieldMapper semanticFieldMapper;
    private final SysReportMetricMapper metricMapper;
    private final SysReportDrillHierarchyMapper hierarchyMapper;
    private final SafeMetricAstParser astParser;
    private final ObjectMapper objectMapper;

    /**
     * 读取指定白名单数据集的完整语义治理总览（字段语义 + 计算指标 + 下钻层级）。
     */
    public ReportSemanticOverviewVO getOverview(String datasetCode) {
        Long tenantId = requireTenantId();
        ReportDataset definition = ReportRegistry.require(datasetCode);
        Long datasetId = resolveDatasetId(tenantId, definition.code());

        List<SysReportSemanticField> savedFields = semanticFieldMapper.selectByDatasetCode(tenantId, definition.code());
        Map<String, SysReportSemanticField> savedByCol = new LinkedHashMap<>();
        if (savedFields != null) {
            for (SysReportSemanticField f : savedFields) {
                savedByCol.put(f.getColumnCode(), f);
            }
        }

        List<ReportSemanticFieldVO> fieldVOs = new ArrayList<>();
        int index = 0;
        for (ReportDataset.Field regField : definition.fields()) {
            index++;
            SysReportSemanticField stored = savedByCol.get(regField.code());
            fieldVOs.add(mergeFieldVO(definition.code(), regField, stored, index));
        }

        Set<String> allFields = collectAllFieldCodes(definition);
        List<SysReportMetric> savedMetrics = metricMapper.selectByDatasetCode(tenantId, definition.code());
        List<ReportMetricVO> metricVOs = new ArrayList<>();
        if (savedMetrics != null) {
            for (SysReportMetric m : savedMetrics) {
                metricVOs.add(toMetricVO(m, allFields));
            }
        }

        List<SysReportDrillHierarchy> savedHierarchies = hierarchyMapper.selectByDatasetCode(tenantId, definition.code());
        List<ReportDrillHierarchyVO> hierarchyVOs = new ArrayList<>();
        if (savedHierarchies != null) {
            for (SysReportDrillHierarchy h : savedHierarchies) {
                hierarchyVOs.add(toHierarchyVO(h));
            }
        }

        ReportSemanticOverviewVO overview = new ReportSemanticOverviewVO();
        overview.setDatasetId(datasetId);
        overview.setDatasetCode(definition.code());
        overview.setDatasetName(definition.name());
        overview.setModule(definition.module());
        overview.setDescription(definition.description());
        overview.setAllowedFunctions(ALLOWED_FUNCTIONS_LIST);
        overview.setFields(fieldVOs);
        overview.setMetrics(metricVOs);
        overview.setHierarchies(hierarchyVOs);
        return overview;
    }

    /**
     * 批量保存数据集字段语义与业务口径。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<ReportSemanticFieldVO> saveSemanticFields(String datasetCode, ReportSemanticFieldsBatchDTO dto) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        ReportDataset definition = ReportRegistry.require(datasetCode);
        Long datasetId = resolveDatasetId(tenantId, definition.code());

        Set<String> registeredCols = collectAllFieldCodes(definition);
        int sortOrder = 0;
        for (ReportSemanticFieldSaveDTO item : dto.getFields()) {
            sortOrder++;
            String colCode = item.getColumnCode().trim();
            if (!registeredCols.contains(colCode)) {
                throw new ServiceException("字段不在数据集白名单内: " + colCode, 400);
            }
            String semanticType = item.getSemanticType().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_SEMANTIC_TYPES.contains(semanticType)) {
                throw new ServiceException("不支持的字段语义类型: " + item.getSemanticType(), 400);
            }
            String formatPattern = (item.getFormatPattern() == null || item.getFormatPattern().isBlank())
                    ? "NONE"
                    : item.getFormatPattern().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_FORMAT_PATTERNS.contains(formatPattern)) {
                throw new ServiceException("不支持的字段格式模板: " + item.getFormatPattern(), 400);
            }
            List<String> validGrains = normalizeTimeGrains(item.getTimeGrains());

            SysReportSemanticField entity = new SysReportSemanticField();
            entity.setTenantId(tenantId);
            entity.setDatasetId(datasetId);
            entity.setDatasetCode(definition.code());
            entity.setColumnCode(colCode);
            entity.setDisplayName(item.getDisplayName().trim());
            entity.setSemanticType(semanticType);
            entity.setDictType(item.getDictType() == null ? null : item.getDictType().trim());
            entity.setFormatPattern(formatPattern);
            entity.setTimeGrainsJson(validGrains.isEmpty() ? null : toJson(validGrains));
            entity.setBusinessDefinition(item.getBusinessDefinition() == null ? "" : item.getBusinessDefinition().trim());
            entity.setFilterableFlag(Boolean.FALSE.equals(item.getFilterable()) ? 0 : 1);
            entity.setDrillableFlag(Boolean.TRUE.equals(item.getDrillable()) ? 1 : 0);
            entity.setSortNo(item.getSortNo() == null ? sortOrder : item.getSortNo());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            semanticFieldMapper.upsertSemanticField(entity);
        }
        return getOverview(definition.code()).getFields();
    }

    /**
     * 在线校验计算指标公式/AST 并返回编译后的安全表达式预览。
     */
    public ReportMetricValidateVO validateMetric(String datasetCode, ReportMetricValidateDTO dto) {
        ReportDataset definition = ReportRegistry.require(datasetCode);
        Set<String> allowedFields = collectAllFieldCodes(definition);
        ReportMetricValidateVO vo = new ReportMetricValidateVO();
        try {
            CompiledMetricExpr compiled = compileFromInput(dto.getFormula(), dto.getExprAst(), allowedFields);
            vo.setValid(Boolean.TRUE);
            vo.setExprAst(compiled.ast());
            vo.setExprDisplay(compiled.displayExpression());
            vo.setCompiledExpression(compiled.compiledExpression());
            vo.setReferencedFields(compiled.referencedFields());
        } catch (ServiceException ex) {
            vo.setValid(Boolean.FALSE);
            vo.setErrorMessage(ex.getMessage());
        }
        return vo;
    }

    /**
     * 新增或更新受控安全计算指标（强经 SafeMetricAstParser 零自由 SQL 门禁）。
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportMetricVO saveMetric(String datasetCode, ReportMetricSaveDTO dto) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        ReportDataset definition = ReportRegistry.require(datasetCode);
        Long datasetId = resolveDatasetId(tenantId, definition.code());
        Set<String> allowedFields = collectAllFieldCodes(definition);

        CompiledMetricExpr compiled = compileFromInput(dto.getFormula(), dto.getExprAst(), allowedFields);

        String formatPattern = (dto.getFormatPattern() == null || dto.getFormatPattern().isBlank())
                ? "NUMBER_2"
                : dto.getFormatPattern().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_FORMAT_PATTERNS.contains(formatPattern)) {
            throw new ServiceException("不支持的指标显示格式: " + dto.getFormatPattern(), 400);
        }
        String status = (dto.getStatus() == null || dto.getStatus().isBlank())
                ? "ACTIVE"
                : dto.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "DISABLED").contains(status)) {
            throw new ServiceException("指标状态仅允许 ACTIVE 或 DISABLED", 400);
        }

        if (dto.getMetricId() == null) {
            String metricCode = dto.getMetricCode().trim();
            if (metricMapper.selectByCode(tenantId, definition.code(), metricCode) != null) {
                throw new ServiceException("同数据集下指标编码已存在: " + metricCode, 409);
            }
            SysReportMetric entity = new SysReportMetric();
            entity.setTenantId(tenantId);
            entity.setDatasetId(datasetId);
            entity.setDatasetCode(definition.code());
            entity.setMetricCode(metricCode);
            entity.setMetricName(dto.getMetricName().trim());
            entity.setExprAstJson(compiled.canonicalAstJson());
            entity.setExprDisplay(compiled.displayExpression());
            entity.setFormatPattern(formatPattern);
            entity.setSupportYoyMomFlag(Boolean.TRUE.equals(dto.getSupportYoyMom()) ? 1 : 0);
            entity.setBusinessDefinition(dto.getBusinessDefinition() == null ? "" : dto.getBusinessDefinition().trim());
            entity.setStatus(status);
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            metricMapper.insertMetric(entity);
            SysReportMetric saved = metricMapper.selectById(tenantId, entity.getMetricId());
            return toMetricVO(saved == null ? entity : saved, allowedFields);
        }

        SysReportMetric existing = metricMapper.selectById(tenantId, dto.getMetricId());
        if (existing == null || !definition.code().equals(existing.getDatasetCode())) {
            throw new ServiceException("计算指标不存在", 404);
        }
        existing.setMetricName(dto.getMetricName().trim());
        existing.setExprAstJson(compiled.canonicalAstJson());
        existing.setExprDisplay(compiled.displayExpression());
        existing.setFormatPattern(formatPattern);
        existing.setSupportYoyMomFlag(Boolean.TRUE.equals(dto.getSupportYoyMom()) ? 1 : 0);
        existing.setBusinessDefinition(dto.getBusinessDefinition() == null ? "" : dto.getBusinessDefinition().trim());
        existing.setStatus(status);
        existing.setVersion(dto.getVersion());
        existing.setUpdateBy(operator);
        int updated = metricMapper.updateMetric(existing);
        if (updated <= 0) {
            throw new ServiceException("计算指标已被他人修改，请刷新后重试", 409);
        }
        return toMetricVO(metricMapper.selectById(tenantId, existing.getMetricId()), allowedFields);
    }

    @Audit(name = "删除BI语义计算指标", spel = "#metricId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteMetric(String datasetCode, Long metricId) {
        Long tenantId = requireTenantId();
        ReportDataset definition = ReportRegistry.require(datasetCode);
        SysReportMetric existing = metricMapper.selectById(tenantId, metricId);
        if (existing == null || !definition.code().equals(existing.getDatasetCode())) {
            throw new ServiceException("计算指标不存在", 404);
        }
        int affected = metricMapper.softDelete(tenantId, metricId, currentOperator());
        if (affected <= 0) {
            throw new ServiceException("删除计算指标失败", 500);
        }
    }

    /**
     * 新增或更新维度下钻层级路径（所有层级列必须属于白名单注册维度且无重复）。
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDrillHierarchyVO saveDrillHierarchy(String datasetCode, ReportDrillHierarchySaveDTO dto) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        ReportDataset definition = ReportRegistry.require(datasetCode);
        Long datasetId = resolveDatasetId(tenantId, definition.code());

        Set<String> allowedDimensions = new LinkedHashSet<>();
        for (ReportDataset.Field field : definition.fields()) {
            if (field.dimension()) {
                allowedDimensions.add(field.code());
            }
        }
        List<String> cleanLevels = new ArrayList<>();
        for (String col : dto.getLevelColumns()) {
            if (col == null || col.isBlank()) {
                continue;
            }
            String trimmed = col.trim();
            if (!allowedDimensions.contains(trimmed)) {
                throw new ServiceException("下钻列必须属于数据集已注册维度字段: " + trimmed, 400);
            }
            if (cleanLevels.contains(trimmed)) {
                throw new ServiceException("下钻路径中不能包含重复维度列: " + trimmed, 400);
            }
            cleanLevels.add(trimmed);
        }
        if (cleanLevels.size() < 2) {
            throw new ServiceException("维度下钻路径至少需要 2 个不同维度列", 400);
        }
        String status = (dto.getStatus() == null || dto.getStatus().isBlank())
                ? "ACTIVE"
                : dto.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "DISABLED").contains(status)) {
            throw new ServiceException("下钻路径状态仅允许 ACTIVE 或 DISABLED", 400);
        }

        if (dto.getHierarchyId() == null) {
            SysReportDrillHierarchy entity = new SysReportDrillHierarchy();
            entity.setTenantId(tenantId);
            entity.setDatasetId(datasetId);
            entity.setDatasetCode(definition.code());
            entity.setHierarchyName(dto.getHierarchyName().trim());
            entity.setLevelColumnsJson(toJson(cleanLevels));
            entity.setStatus(status);
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            hierarchyMapper.insertHierarchy(entity);
            SysReportDrillHierarchy saved = hierarchyMapper.selectById(tenantId, entity.getHierarchyId());
            return toHierarchyVO(saved == null ? entity : saved);
        }

        SysReportDrillHierarchy existing = hierarchyMapper.selectById(tenantId, dto.getHierarchyId());
        if (existing == null || !definition.code().equals(existing.getDatasetCode())) {
            throw new ServiceException("维度下钻路径不存在", 404);
        }
        existing.setHierarchyName(dto.getHierarchyName().trim());
        existing.setLevelColumnsJson(toJson(cleanLevels));
        existing.setStatus(status);
        existing.setVersion(dto.getVersion());
        existing.setUpdateBy(operator);
        int updated = hierarchyMapper.updateHierarchy(existing);
        if (updated <= 0) {
            throw new ServiceException("下钻路径已被他人修改，请刷新后重试", 409);
        }
        return toHierarchyVO(hierarchyMapper.selectById(tenantId, existing.getHierarchyId()));
    }

    @Audit(name = "删除BI维度下钻层级", spel = "#hierarchyId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteDrillHierarchy(String datasetCode, Long hierarchyId) {
        Long tenantId = requireTenantId();
        ReportDataset definition = ReportRegistry.require(datasetCode);
        SysReportDrillHierarchy existing = hierarchyMapper.selectById(tenantId, hierarchyId);
        if (existing == null || !definition.code().equals(existing.getDatasetCode())) {
            throw new ServiceException("维度下钻路径不存在", 404);
        }
        int affected = hierarchyMapper.softDelete(tenantId, hierarchyId, currentOperator());
        if (affected <= 0) {
            throw new ServiceException("删除下钻路径失败", 500);
        }
    }

    private CompiledMetricExpr compileFromInput(String formula, MetricExprNode exprAst, Set<String> allowedFields) {
        if (formula != null && !formula.isBlank()) {
            return astParser.parseAndCompileFormula(formula, allowedFields);
        }
        if (exprAst != null) {
            return astParser.compileAst(exprAst, allowedFields);
        }
        throw new ServiceException("请提供受控计算指标公式或结构化 AST", 400);
    }

    private ReportSemanticFieldVO mergeFieldVO(
            String datasetCode,
            ReportDataset.Field regField,
            SysReportSemanticField stored,
            int defaultSortNo) {
        ReportSemanticFieldVO vo = new ReportSemanticFieldVO();
        vo.setDatasetCode(datasetCode);
        vo.setColumnCode(regField.code());
        vo.setPhysicalType(regField.type());
        vo.setDimension(regField.dimension());
        vo.setAllowedAggregates(regField.aggregates());

        if (stored != null) {
            vo.setFieldId(stored.getFieldId());
            vo.setDisplayName(stored.getDisplayName());
            vo.setSemanticType(stored.getSemanticType());
            vo.setDictType(stored.getDictType());
            vo.setFormatPattern(stored.getFormatPattern());
            vo.setTimeGrains(parseStringList(stored.getTimeGrainsJson()));
            vo.setBusinessDefinition(stored.getBusinessDefinition());
            vo.setFilterable(Integer.valueOf(1).equals(stored.getFilterableFlag()));
            vo.setDrillable(Integer.valueOf(1).equals(stored.getDrillableFlag()));
            vo.setSortNo(stored.getSortNo());
        } else {
            vo.setDisplayName(regField.name());
            vo.setSemanticType(defaultSemanticType(regField));
            vo.setFormatPattern(defaultFormatPattern(regField));
            vo.setTimeGrains("DATE".equalsIgnoreCase(regField.type()) ? List.of("YEAR", "QUARTER", "MONTH", "DAY") : Collections.emptyList());
            vo.setBusinessDefinition("");
            vo.setFilterable(regField.dimension() || !regField.operators().isEmpty());
            vo.setDrillable(regField.dimension());
            vo.setSortNo(defaultSortNo);
        }
        return vo;
    }

    private ReportMetricVO toMetricVO(SysReportMetric entity, Set<String> allowedFields) {
        ReportMetricVO vo = new ReportMetricVO();
        vo.setMetricId(entity.getMetricId());
        vo.setDatasetCode(entity.getDatasetCode());
        vo.setMetricCode(entity.getMetricCode());
        vo.setMetricName(entity.getMetricName());
        vo.setExprDisplay(entity.getExprDisplay());
        vo.setFormatPattern(entity.getFormatPattern());
        vo.setSupportYoyMom(Integer.valueOf(1).equals(entity.getSupportYoyMomFlag()));
        vo.setBusinessDefinition(entity.getBusinessDefinition());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setUpdateTime(entity.getUpdateTime());
        try {
            MetricExprNode ast = objectMapper.readValue(entity.getExprAstJson(), MetricExprNode.class);
            vo.setExprAst(ast);
            CompiledMetricExpr compiled = astParser.compileAst(ast, allowedFields);
            vo.setCompiledExpression(compiled.compiledExpression());
            vo.setReferencedFields(compiled.referencedFields());
        } catch (Exception ex) {
            vo.setCompiledExpression("");
            vo.setReferencedFields(Collections.emptyList());
        }
        return vo;
    }

    private ReportDrillHierarchyVO toHierarchyVO(SysReportDrillHierarchy entity) {
        ReportDrillHierarchyVO vo = new ReportDrillHierarchyVO();
        vo.setHierarchyId(entity.getHierarchyId());
        vo.setDatasetCode(entity.getDatasetCode());
        vo.setHierarchyName(entity.getHierarchyName());
        vo.setLevelColumns(parseStringList(entity.getLevelColumnsJson()));
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private String defaultSemanticType(ReportDataset.Field field) {
        if (!field.dimension()) {
            return "MEASURE_RAW";
        }
        if ("DATE".equalsIgnoreCase(field.type())) {
            return "TIME";
        }
        String code = field.code().toUpperCase(Locale.ROOT);
        if (code.contains("DEPARTMENT") || code.contains("DEPT")) {
            return "ORG_DEPT";
        }
        if (code.contains("OWNER") || code.contains("EMPLOYEE") || code.contains("HANDLER") || code.contains("CUSTODIAN")) {
            return "ORG_USER";
        }
        if (code.contains("STATUS") || code.contains("STAGE") || code.contains("TYPE")) {
            return "DICT";
        }
        return "DIMENSION";
    }

    private String defaultFormatPattern(ReportDataset.Field field) {
        if (field.dimension()) {
            return "NONE";
        }
        String code = field.code().toUpperCase(Locale.ROOT);
        if (code.contains("AMOUNT") || code.contains("QUOTA")) {
            return "CURRENCY_CNY";
        }
        if (code.contains("COUNT")) {
            return "INTEGER";
        }
        if (code.contains("MINUTES") || code.contains("SECONDS") || code.contains("HOURS")) {
            return "HOURS";
        }
        return "NUMBER_2";
    }

    private Set<String> collectAllFieldCodes(ReportDataset definition) {
        Set<String> fields = new LinkedHashSet<>();
        for (ReportDataset.Field field : definition.fields()) {
            fields.add(field.code());
        }
        return fields;
    }

    private List<String> normalizeTimeGrains(List<String> grains) {
        if (grains == null || grains.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> clean = new ArrayList<>();
        for (String grain : grains) {
            if (grain == null || grain.isBlank()) {
                continue;
            }
            String upper = grain.trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_TIME_GRAINS.contains(upper)) {
                throw new ServiceException("不支持的时间聚合粒度: " + grain, 400);
            }
            if (!clean.contains(upper)) {
                clean.add(upper);
            }
        }
        return clean;
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() { });
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private Long resolveDatasetId(Long tenantId, String datasetCode) {
        SysReportDataset registered = datasetMapper.byCode(tenantId, datasetCode);
        return (registered != null && registered.getDatasetId() != null) ? registered.getDatasetId() : 0L;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ServiceException("BI 语义配置序列化失败", 500, ex);
        }
    }

    private Long requireTenantId() {
        Long tenantId = SecurityUtils.getTenantId();
        if (tenantId == null || tenantId <= 0L) {
            throw new ServiceException("缺少有效租户上下文", 401);
        }
        return tenantId;
    }

    private String currentOperator() {
        String username = SecurityUtils.getUsername();
        return (username == null || username.isBlank()) ? "system" : username;
    }
}
