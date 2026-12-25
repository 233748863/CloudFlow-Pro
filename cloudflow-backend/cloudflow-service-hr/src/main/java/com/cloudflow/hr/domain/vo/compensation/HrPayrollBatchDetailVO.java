package com.cloudflow.hr.domain.vo.compensation;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "HrPayrollBatchDetailVO", description = "薪资批次详情 VO")
public class HrPayrollBatchDetailVO {

    private HrPayrollBatchVO batch;
    private List<HrPayrollBatchEmployeeVO> employees;
    private Long processed;
}
