package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import lombok.Data;

@Data
@TableName("hr_shift")
public class HrShift implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String shiftCode;

    private String shiftName;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer breakMinutes;

    private Integer workMinutes;

    private Integer checkinWindowBeforeMinutes;

    private Integer checkoutWindowAfterMinutes;

    private Integer lateGraceMinutes;

    private Integer earlyExitGraceMinutes;

    private BigDecimal halfDayHoursThreshold;

    private BigDecimal absentHoursThreshold;

    private String workingHoursCalcMode;

    private String checkinDetermineMode;

    private Long holidayCalendarId;

    private Integer autoAttendanceFlag;

    private LocalDate processAttendanceAfter;

    private Integer markOnHolidayFlag;

    private Integer overtimeThresholdMinutes;

    private String color;

    private Integer status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;
}
