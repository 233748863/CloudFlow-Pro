package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.DutySchedule;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 值班排班请求/查询参数
 */
@Data
public class DutyScheduleRequest {

    private Long scheduleId;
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
    private String status;
    private String swapReason;
    private String remark;
    private Integer version;

    public DutySchedule toEntity() {
        DutySchedule entity = new DutySchedule();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
