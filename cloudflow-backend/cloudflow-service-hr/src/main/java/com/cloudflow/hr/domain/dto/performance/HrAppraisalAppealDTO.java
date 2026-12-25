package com.cloudflow.hr.domain.dto.performance;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(name = "HrAppraisalAppealDTO", description = "绩效结果申诉入参")
public class HrAppraisalAppealDTO {

    @Schema(description = "申诉标题（留空则自动生成）")
    private String subject;

    @NotBlank(message = "申诉说明不能为空")
    @Schema(description = "申诉详细说明")
    private String description;

    @Schema(description = "申诉事由")
    private String cause;

    @Schema(description = "诉求")
    private String expectation;

    @Schema(description = "优先级：LOW/NORMAL/HIGH/URGENT")
    private String priority;
}
