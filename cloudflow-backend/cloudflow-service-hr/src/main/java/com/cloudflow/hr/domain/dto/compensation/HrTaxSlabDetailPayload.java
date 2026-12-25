package com.cloudflow.hr.domain.dto.compensation;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(name = "HrTaxSlabDetailPayload", description = "个税税率档位保存入参")
public class HrTaxSlabDetailPayload {

    @Schema(description = "所属税率表 ID")
    private Long slabId;

    @Schema(description = "档次序号")
    private Integer levelNo;

    @Schema(description = "应纳税所得额下限")
    private BigDecimal fromAmount;

    @Schema(description = "应纳税所得额上限")
    private BigDecimal toAmount;

    @Schema(description = "税率（百分比，如 3.00）")
    private BigDecimal taxRate;

    @Schema(description = "速算扣除数")
    private BigDecimal quickDeduction;
}
