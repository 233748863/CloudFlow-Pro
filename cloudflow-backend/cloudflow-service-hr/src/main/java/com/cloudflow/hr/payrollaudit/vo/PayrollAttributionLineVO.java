package com.cloudflow.hr.payrollaudit.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 确定性财务差额归因单行 VO（所有归因行 netImpact 之和严格等于 netDelta，误差 0.00）。
 */
@Data
@Schema(name = "PayrollAttributionLineVO", description = "发薪差额确定性归因分项 VO")
public class PayrollAttributionLineVO {

    @Schema(description = "归因项编码")
    private String itemKey;

    @Schema(description = "归因项名称")
    private String itemName;

    @Schema(description = "对实发影响方向(INCREASE/DECREASE/NEUTRAL)")
    private String direction;

    @Schema(description = "上期原始金额")
    private BigDecimal prevAmount;

    @Schema(description = "本期原始金额")
    private BigDecimal currAmount;

    @Schema(description = "对实发环比差额的有符号影响金额")
    private BigDecimal netImpact;

    @Schema(description = "确定性计算口径说明")
    private String formulaNote;
}
