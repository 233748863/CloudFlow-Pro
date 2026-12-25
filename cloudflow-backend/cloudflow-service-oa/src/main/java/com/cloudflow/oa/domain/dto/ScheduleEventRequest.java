package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.SysScheduleEvent;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 日程事件新增/编辑请求
 */
@Data
public class ScheduleEventRequest {

    private Long eventId;
    private String title;
    private String description;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
    private LocalDateTime endTime;

    private Boolean isAllDay;
    private String type;
    private Long roomId;
    private String attendees;
    private String joinUrl;
    private String meetingPlatform;
    private String reminders;
    private String recurrenceRule;
    private LocalDate recurrenceEndDate;
    private String timezoneId;
    private Integer expectedAttendees;
    private Integer version;

    public SysScheduleEvent toEntity() {
        SysScheduleEvent entity = new SysScheduleEvent();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
