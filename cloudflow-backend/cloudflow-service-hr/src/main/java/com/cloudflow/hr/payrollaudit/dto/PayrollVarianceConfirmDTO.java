package com.cloudflow.hr.payrollaudit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 单条高波动预警人工核实确认请求 DTO。
 */
@Data
@Schema(name = "PayrollVarianceConfirmDTO", description = "发薪差异预警单条核实确认请求")
public class PayrollVarianceConfirmDTO {

    @NotBlank(message = "核实说明不能为空")
    @Size(max = 500, message = "核实说明长度不能超过500个字符")
    @Schema(description = "核实确认说明", requiredMode = Schema.RequiredMode.REQUIRED)
    private String remark;
}
