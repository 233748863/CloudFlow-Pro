package com.cloudflow.hr.payrollaudit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 重算发薪前环比差异审计请求 DTO（支持自定义波动阈值）。
 */
@Data
@Schema(name = "PayrollVarianceRegenerateDTO", description = "发薪前环比差异审计重算参数")
public class PayrollVarianceRegenerateDTO {

    @DecimalMin(value = "0.01", message = "百分比预警阈值须大于0")
    @DecimalMax(value = "1000.00", message = "百分比预警阈值不能超过1000%")
    @Schema(description = "高波动百分比阈值(%)，不传默认15.00")
    private BigDecimal warnPctThreshold;

    @DecimalMin(value = "0.01", message = "绝对差额预警阈值须大于0")
    @Schema(description = "高波动绝对差额阈值(元)，不传默认2000.00")
    private BigDecimal warnAbsThreshold;
}
