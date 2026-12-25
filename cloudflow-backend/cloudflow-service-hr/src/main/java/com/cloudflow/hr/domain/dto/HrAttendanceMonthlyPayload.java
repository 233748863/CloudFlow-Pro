package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrAttendanceMonthlyPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Integer year;
    private Integer month;
    private BigDecimal workDays;
    private BigDecimal actualDays;
    private Integer lateTimes;
    private Integer earlyTimes;
    private BigDecimal absentDays;
    private BigDecimal leaveDays;
    private BigDecimal overtimeHours;
    private BigDecimal attendanceRate;
    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
