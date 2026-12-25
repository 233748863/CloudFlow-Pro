package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.DutySchedule;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 值班排班视图对象
 */
@Data
public class DutyScheduleVO {

    private Long scheduleId;
    private Long tenantId;
    private String title;
    private String scheduleType;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dutyDate;

    private String shiftType;
    private String startTime;
    private String endTime;
    private Long userId;
    private String userName;
    private Long backupUserId;
    private String backupUserName;
    private Long deptId;
    private String deptName;
    private String location;
    private String dutyContent;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkInTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkOutTime;

    private String status;
    private String swapReason;
    private String remark;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static DutyScheduleVO from(DutySchedule entity) {
        if (entity == null) {
            return null;
        }
        DutyScheduleVO vo = new DutyScheduleVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
