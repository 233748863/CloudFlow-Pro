package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaMeetingMinutes;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 会议纪要视图对象
 */
@Data
public class MeetingMinutesVO {

    private Long id;
    private String meetingTitle;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime meetingTime;

    private String roomId;
    private String location;
    private Long organizerId;
    private String organizerName;
    private Long scheduleEventId;
    private String minutesContent;
    private String decisions;
    private String attachmentUrl;
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmedTime;

    private Integer attendeeCount;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static MeetingMinutesVO from(OaMeetingMinutes entity) {
        if (entity == null) {
            return null;
        }
        MeetingMinutesVO vo = new MeetingMinutesVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
