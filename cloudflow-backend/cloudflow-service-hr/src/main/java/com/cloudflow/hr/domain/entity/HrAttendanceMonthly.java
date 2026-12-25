package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_attendance_monthly")
public class HrAttendanceMonthly implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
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

    @Version
    private Integer version;

    private LocalDateTime updateTime;
}
