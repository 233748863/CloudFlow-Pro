package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.MeetingRoom;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalTime;

/**
 * 会议室新增/编辑请求
 */
@Data
public class MeetingRoomRequest {

    private Long roomId;
    private String name;
    private Integer capacity;
    private String location;
    private String equipment;
    private String equipmentTags;
    private LocalTime openTime;
    private LocalTime closeTime;
    private String bookableWeekdays;
    private Long holidayCalendarId;
    private Integer holidayBookableFlag;
    private Integer minBookingMinutes;
    private Integer maxBookingMinutes;
    private Integer advanceBookingDays;
    private Integer needApprovalFlag;
    private Long approverId;
    private Integer bufferMinutes;
    private Long photoFileId;
    private String status;
    private Integer version;

    public MeetingRoom toEntity() {
        MeetingRoom entity = new MeetingRoom();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
