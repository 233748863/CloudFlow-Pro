package com.cloudflow.hr.domain.dto.compensation;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

@Data
@Schema(name = "HrPayrollPeriodPayload", description = "薪资周期保存入参")
public class HrPayrollPeriodPayload {

    @Schema(description = "周期名称")
    private String periodName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @Schema(description = "开始日期")
    private LocalDate startDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @Schema(description = "结束日期")
    private LocalDate endDate;

    @Schema(description = "发薪频率：MONTHLY/SEMI_MONTHLY/WEEKLY")
    private String frequency;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @Schema(description = "发薪日")
    private LocalDate payDate;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "备注")
    private String remark;
}
