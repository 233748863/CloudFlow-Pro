package com.cloudflow.hr.domain.vo.compensation;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Schema(name = "HrPayrollBatchEmployeeVO", description = "薪资批次员工明细 VO")
public class HrPayrollBatchEmployeeVO {

    private Long batchEmployeeId;
    private Long batchId;
    private Long employeeId;
    private String employeeName;
    private Long salarySlipId;
    private String calcStatus;
    private String errorMessage;
    private BigDecimal grossTotal;
    private BigDecimal netTotal;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
