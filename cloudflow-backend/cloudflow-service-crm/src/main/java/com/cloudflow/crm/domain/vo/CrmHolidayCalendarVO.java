package com.cloudflow.crm.domain.vo;

import com.cloudflow.common.holiday.domain.HolidayCalendar;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalTime;

@Data
public class CrmHolidayCalendarVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long calendarId;
    private Long tenantId;
    private String calendarCode;
    private String calendarName;
    private String region;
    private Integer defaultFlag;
    private String weeklyRestDays;
    private LocalTime workStartTime;
    private LocalTime workEndTime;
    private LocalTime lunchStartTime;
    private LocalTime lunchEndTime;
    private String status;
    private String remark;

    public static CrmHolidayCalendarVO from(HolidayCalendar entity) {
        if (entity == null) {
            return null;
        }
        CrmHolidayCalendarVO vo = new CrmHolidayCalendarVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
