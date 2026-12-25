package com.cloudflow.hr.domain.vo.attendance;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrLeaveLedgerVO {
    private Long ledgerId;
    private Long employeeId;
    private Long leaveTypeId;
    private Long leavePeriodId;
    private Long periodId;
    private BigDecimal runningBalance;
    private String transactionType;
    private String sourceBizType;
    private String sourceBizId;
    private String sourceEventKey;
    private BigDecimal leaveDays;
    private String quantityUnit;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fromDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate toDate;
    private Integer carryForwardFlag;
    private Integer expiredFlag;
    private Integer lwpFlag;
    private Long reversalOfId;
    private Long operatorId;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
