package com.cloudflow.hr.domain.dto.compensation;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Schema(name = "HrTaxSlabPayload", description = "个税税率表保存入参")
public class HrTaxSlabPayload {

    @Schema(description = "税率表名称")
    private String slabName;

    @Schema(description = "适用地区")
    private String region;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @Schema(description = "生效起")
    private LocalDate effectiveFrom;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @Schema(description = "生效止")
    private LocalDate effectiveTo;

    @Schema(description = "月起征点金额")
    private BigDecimal thresholdAmount;

    @Schema(description = "状态：DRAFT/ACTIVE/INACTIVE")
    private String status;

    @Schema(description = "备注")
    private String remark;
}
