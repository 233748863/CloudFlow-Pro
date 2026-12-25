package com.cloudflow.hr.domain.vo.attendance;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrAttendanceCheckinVO {
    private Long checkinId;
    private Long employeeId;
    private String logType;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkTime;
    private Long shiftId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate attendanceDate;
    private String deviceId;
    private String checkMethod;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String locationName;
    private Integer locationValidFlag;
    private Integer offshiftFlag;
    private Long overtimeTypeId;
    private Long overtimeRequestId;
    private Integer skipAutoFlag;
    private Long attendanceRecordId;
    private Long photoFileId;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
