package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaMeetingMinutes;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 会议纪要新增/编辑请求
 */
@Data
public class MeetingMinutesRequest {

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
    private Integer version;

    public OaMeetingMinutes toEntity() {
        OaMeetingMinutes entity = new OaMeetingMinutes();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
