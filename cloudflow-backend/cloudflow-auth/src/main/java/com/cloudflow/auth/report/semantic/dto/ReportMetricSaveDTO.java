package com.cloudflow.auth.report.semantic.dto;

import com.cloudflow.auth.report.semantic.ast.MetricExprNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * BI 受控计算指标创建/更新入参（支持受控公式或结构化 AST，零自由 SQL）。
 */
@Data
public class ReportMetricSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long metricId;

    @NotBlank(message = "指标编码不能为空")
    @Size(max = 64, message = "指标编码不能超过64个字符")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{1,63}$", message = "指标编码须以字母开头，仅含字母数字或下划线")
    private String metricCode;

    @NotBlank(message = "指标中文名称不能为空")
    @Size(max = 128, message = "指标名称不能超过128个字符")
    private String metricName;

    /** 受控公式文本，如 SAFE_DIV(SUM(RECEIVED_AMOUNT), SUM(PLANNED_AMOUNT)) */
    @Size(max = 500, message = "公式文本不能超过500个字符")
    private String formula;

    /** 结构化 AST（与 formula 至少提供一项） */
    private MetricExprNode exprAst;

    /** CURRENCY_CNY / PERCENT_2 / INTEGER / NUMBER_2 / HOURS */
    private String formatPattern;

    private Boolean supportYoyMom;

    @Size(max = 500, message = "业务口径说明不能超过500个字符")
    private String businessDefinition;

    private String status;
    private Integer version;
}
