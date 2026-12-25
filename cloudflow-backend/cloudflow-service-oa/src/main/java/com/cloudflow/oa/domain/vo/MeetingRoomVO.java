package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.MeetingRoom;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 会议室视图对象
 */
@Data
public class MeetingRoomVO {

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

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static MeetingRoomVO from(MeetingRoom room) {
        if (room == null) {
            return null;
        }
        MeetingRoomVO vo = new MeetingRoomVO();
        BeanUtils.copyProperties(room, vo);
        return vo;
    }
}
