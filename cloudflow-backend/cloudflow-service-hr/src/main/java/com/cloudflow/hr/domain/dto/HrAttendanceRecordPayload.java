package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrAttendanceRecordPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private LocalDate attendanceDate;
    private Long shiftId;
    private Integer workMinutes;
    private Integer expectedMinutes;
    private Integer lateMinutes;
    private Integer earlyExitMinutes;
    private Integer overtimeMinutes;
    private LocalDateTime firstCheckinTime;
    private LocalDateTime lastCheckoutTime;
    private Integer checkinCount;
    private Integer halfDayFlag;
    private Integer absentFlag;
    private String dateType;
    private String status;
    private LocalDateTime recalcTime;
    private Integer manualAdjustedFlag;
    private Long appealId;
    private String remark;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
