package com.cloudflow.hr.payrollaudit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 批量核实确认高波动预警项请求 DTO。
 */
@Data
@Schema(name = "PayrollVarianceBatchConfirmDTO", description = "发薪差异预警批量核实确认请求")
public class PayrollVarianceBatchConfirmDTO {

    @NotEmpty(message = "请选择需要确认的预警项")
    @Schema(description = "待确认预警明细 ID 列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Long> itemIds;

    @NotBlank(message = "核实说明不能为空")
    @Size(max = 500, message = "核实说明长度不能超过500个字符")
    @Schema(description = "批量核实确认说明", requiredMode = Schema.RequiredMode.REQUIRED)
    private String remark;
}
