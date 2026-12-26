package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.SysScheduleEvent;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 日程/会议事件视图对象
 */
@Data
public class ScheduleEventVO {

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
    private Long creatorId;
    private String attendees;
    private List<AttendeeItem> attendeeUsers;
    private List<String> attendeeNames;
    private String joinUrl;
    private String meetingPlatform;
    private String reminders;
    private String recurrenceRule;
    private LocalDate recurrenceEndDate;
    private String recurrenceRole;
    private Long parentEventId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime originalStartTime;

    private Integer recurrenceExceptionFlag;
    private Integer sourceSeriesVersion;
    private String timezoneId;
    private String status;
    private String approvalStatus;
    private String instanceId;
    private Integer expectedAttendees;
    private Integer bufferMinutesSnapshot;
    private Integer scheduleVersion;
    private Integer version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
    private LocalDateTime updateTime;

    public static ScheduleEventVO from(SysScheduleEvent event) {
        if (event == null) {
            return null;
        }
        ScheduleEventVO vo = new ScheduleEventVO();
        BeanUtils.copyProperties(event, vo);
        return vo;
    }

    @Data
    public static class AttendeeItem {
        private Long userId;
        private String name;

        public AttendeeItem() {
        }

        public AttendeeItem(Long userId, String name) {
            this.userId = userId;
            this.name = name;
        }
    }
}
