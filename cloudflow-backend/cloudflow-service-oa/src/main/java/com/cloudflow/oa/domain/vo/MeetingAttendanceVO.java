package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaMeetingAttendance;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 会议出席记录视图对象
 */
@Data
public class MeetingAttendanceVO {

    private Long id;
    private Long minutesId;
    private Long scheduleEventId;
    private String acceptanceStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime responseTime;

    private Integer invitationVersion;
    private Long userId;
    private String userName;
    private String attendStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkInTime;

    private String remark;

    public static MeetingAttendanceVO from(OaMeetingAttendance entity) {
        if (entity == null) {
            return null;
        }
        MeetingAttendanceVO vo = new MeetingAttendanceVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
