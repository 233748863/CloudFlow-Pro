package com.cloudflow.hr.domain.vo.compensation;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrPaidSalaryOptionVO", description = "已发工资单可补正选项 VO")
public class HrPaidSalaryOptionVO {

    private String salarySlipId;
    private String periodMonth;
}
