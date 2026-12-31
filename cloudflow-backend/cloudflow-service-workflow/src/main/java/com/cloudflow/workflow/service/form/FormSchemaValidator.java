package com.cloudflow.workflow.service.form;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.CrossFieldValidation;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.SubTableColumn;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.TabPaneDef;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.exception.WorkflowException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * FormSchemaDSL v2 解析、容器扁平化与数据强校验器（支持 42 类控件、明细子表与表单级跨字段校验）。
 */
@Component
@RequiredArgsConstructor
public class FormSchemaValidator {

    private static final Set<String> LAYOUT_TYPES = Set.of("section", "tabs", "collapse", "divider", "description");
    private static final Map<String, Pattern> SAFE_REGEX_PRESETS = Map.of(
            "PHONE", Pattern.compile("^1[3-9]\\d{9}$"),
            "EMAIL", Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"),
            "ID_CARD", Pattern.compile("^[1-9]\\d{16}[0-9Xx]$"),
            "TAX_NO", Pattern.compile("^[0-9A-Z]{15,20}$"),
            "POSTAL", Pattern.compile("^\\d{6}$")
    );

    private final SafeExpressionEvaluator expressionEvaluator;
    private final ObjectMapper objectMapper;

    public FormSchemaDsl parse(String schemaJson) {
        if (schemaJson == null || schemaJson.isBlank()) {
            return new FormSchemaDsl();
        }
        try {
            FormSchemaDsl dsl = objectMapper.readValue(schemaJson, FormSchemaDsl.class);
            return dsl != null ? dsl : new FormSchemaDsl();
        } catch (Exception ex) {
            throw WorkflowException.validationError("表单 Schema JSON 格式非法: " + ex.getMessage());
        }
    }

    /**
     * 将嵌套在 section / tabs / collapse 容器中的所有业务字段递归展开。
     */
    public List<FormItemDef> flattenInputItems(FormSchemaDsl dsl) {
        List<FormItemDef> result = new ArrayList<>();
        if (dsl == null || dsl.getItems() == null) {
            return result;
        }
        collectItems(dsl.getItems(), result);
        return result;
    }

    private void collectItems(List<FormItemDef> items, List<FormItemDef> out) {
        if (items == null) {
            return;
        }
        for (FormItemDef item : items) {
            if (item == null || item.getType() == null) {
                continue;
            }
            String type = item.getType().trim().toLowerCase();
            if ("tabs".equals(type) && item.getPanes() != null) {
                for (TabPaneDef pane : item.getPanes()) {
                    collectItems(pane.getChildren(), out);
                }
            } else if (LAYOUT_TYPES.contains(type)) {
                collectItems(item.getChildren(), out);
            } else {
                out.add(item);
            }
        }
    }

    public void validateSubmission(FormSchemaDsl schema, Map<String, Object> formData,
                                   Map<String, FieldPermissionVO> permissions, boolean strictRequired) {
        if (schema == null) {
            return;
        }
        Map<String, Object> data = formData != null ? formData : Map.of();
        Map<String, Object> evalCtx = new LinkedHashMap<>(data);
        evalCtx.put("form", data);

        List<FormItemDef> fields = flattenInputItems(schema);
        List<String> errors = new ArrayList<>();

        for (FormItemDef field : fields) {
            if (field.getId() == null || field.getId().isBlank()) {
                continue;
            }
            FieldPermissionVO perm = permissions != null ? permissions.get(field.getId()) : null;
            if (perm != null && !perm.isVisible()) {
                continue;
            }
            if (field.getVisibleExpr() != null && !field.getVisibleExpr().isBlank()
                    && !expressionEvaluator.evaluateBooleanExpr(field.getVisibleExpr(), evalCtx)) {
                continue;
            }
            boolean required = perm != null ? perm.isRequired() : Boolean.TRUE.equals(field.getRequired());
            Object value = data.get(field.getId());
            if (strictRequired && required && isBlankValue(value)) {
                errors.add("字段「" + field.getLabel() + "」不能为空");
                continue;
            }
            if (isBlankValue(value)) {
                continue;
            }
            validateFieldConstraints(field, value, errors);
        }

        // 表单级跨字段提交校验（如：报销总额 <= 出差预算总额）
        if (strictRequired && schema.getCrossFieldValidations() != null) {
            for (CrossFieldValidation cfv : schema.getCrossFieldValidations()) {
                if (cfv.getExpr() == null || cfv.getExpr().isBlank()) {
                    continue;
                }
                if (!expressionEvaluator.evaluateBooleanExpr(cfv.getExpr(), evalCtx)) {
                    errors.add(cfv.getMessage() != null && !cfv.getMessage().isBlank()
                            ? cfv.getMessage() : "表单跨字段业务校验未通过");
                }
            }
        }

        if (!errors.isEmpty()) {
            throw WorkflowException.validationError(String.join("；", errors));
        }
    }

    private void validateFieldConstraints(FormItemDef field, Object value, List<String> errors) {
        String type = field.getType() != null ? field.getType().toLowerCase() : "";
        if ("sub-table".equals(type) && value instanceof List<?> rows) {
            if (field.getMaxRows() != null && rows.size() > field.getMaxRows()) {
                errors.add("明细表「" + field.getLabel() + "」行数不能超过 " + field.getMaxRows() + " 行");
            }
            if (field.getColumns() != null) {
                for (int i = 0; i < rows.size(); i++) {
                    Object rowObj = rows.get(i);
                    if (!(rowObj instanceof Map<?, ?> rowMap)) {
                        continue;
                    }
                    for (SubTableColumn col : field.getColumns()) {
                        if (Boolean.TRUE.equals(col.getRequired()) && isBlankValue(rowMap.get(col.getId()))) {
                            errors.add("明细表「" + field.getLabel() + "」第 " + (i + 1) + " 行「" + col.getLabel() + "」不能为空");
                        }
                    }
                }
            }
            return;
        }
        if ("number".equals(type) || "money".equals(type) || "slider".equals(type) || "rating".equals(type)) {
            try {
                BigDecimal num = new BigDecimal(String.valueOf(value).trim());
                if (field.getMin() != null && num.compareTo(field.getMin()) < 0) {
                    errors.add("字段「" + field.getLabel() + "」不能小于 " + field.getMin());
                }
                if (field.getMax() != null && num.compareTo(field.getMax()) > 0) {
                    errors.add("字段「" + field.getLabel() + "」不能大于 " + field.getMax());
                }
            } catch (NumberFormatException ex) {
                errors.add("字段「" + field.getLabel() + "」必须为有效数字");
            }
            return;
        }
        String text = String.valueOf(value);
        if (field.getMinLength() != null && text.length() < field.getMinLength()) {
            errors.add("字段「" + field.getLabel() + "」长度不能少于 " + field.getMinLength() + " 个字符");
        }
        if (field.getMaxLength() != null && text.length() > field.getMaxLength()) {
            errors.add("字段「" + field.getLabel() + "」长度不能超过 " + field.getMaxLength() + " 个字符");
        }
        if (field.getRegexPreset() != null && SAFE_REGEX_PRESETS.containsKey(field.getRegexPreset())) {
            if (!SAFE_REGEX_PRESETS.get(field.getRegexPreset()).matcher(text).matches()) {
                errors.add("字段「" + field.getLabel() + "」格式不符合要求");
            }
        }
    }

    private boolean isBlankValue(Object val) {
        if (val == null) {
            return true;
        }
        if (val instanceof String s) {
            return s.isBlank();
        }
        if (val instanceof Collection<?> col) {
            return col.isEmpty();
        }
        if (val instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return false;
    }
}
