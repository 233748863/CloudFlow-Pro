package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaMeetingAttendance;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 会议出席登记请求
 */
@Data
public class MeetingAttendanceRequest {

    private Long id;
    private Long minutesId;
    private Long scheduleEventId;
    private Long userId;
    private String userName;
    private String attendStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkInTime;

    private String remark;

    public OaMeetingAttendance toEntity() {
        OaMeetingAttendance entity = new OaMeetingAttendance();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
