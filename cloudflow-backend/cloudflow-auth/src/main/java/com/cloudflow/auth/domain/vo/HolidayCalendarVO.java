package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 节假日日历视图对象。
 */
@Data
public class HolidayCalendarVO {
    private Long calendarId;
    private String calendarCode;
    private String calendarName;
    private String regionCode;
    private Integer defaultFlag;
    private String status;
    private String remark;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
