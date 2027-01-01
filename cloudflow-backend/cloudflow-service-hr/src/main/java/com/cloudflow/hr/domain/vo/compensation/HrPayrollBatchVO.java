package com.cloudflow.hr.domain.vo.compensation;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(name = "HrPayrollBatchVO", description = "薪资批次 VO")
public class HrPayrollBatchVO {

    private Long batchId;
    private String batchNo;
    private Long payrollPeriodId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate postingDate;
    private List<Long> filterDeptIds;
    private List<Long> filterPositionIds;
    private List<Long> filterJobLevelIds;
    private String filterEmployeeType;
    private List<Long> filterEmployeeIds;
    private Integer employeeCount;
    private Integer validateAttendanceFlag;
    private Integer deductUnverifiedFlag;
    private String status;
    private Integer slipCreatedFlag;
    private Integer slipSubmittedFlag;
    private BigDecimal totalGross;
    private BigDecimal totalDeduction;
    private BigDecimal totalTax;
    private BigDecimal totalNet;
    private String errorMessage;
    private String instanceId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime calcStartTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime calcEndTime;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private String varianceAuditStatus;
    private Integer varianceBlockerCount;
    private Integer varianceWarningCount;
    private Integer varianceConfirmedWarningCount;
}
