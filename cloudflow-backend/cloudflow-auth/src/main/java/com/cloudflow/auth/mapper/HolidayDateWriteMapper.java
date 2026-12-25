package com.cloudflow.auth.mapper;

import com.cloudflow.common.holiday.domain.HolidayDate;
import com.cloudflow.common.holiday.domain.HolidayCalendar;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface HolidayDateWriteMapper {
    Long lockTenant(@Param("tenantId") Long tenantId);

    List<HolidayCalendar> lockDefaultCalendars(@Param("tenantId") Long tenantId, @Param("exceptId") Long exceptId);

    Long lockCalendar(@Param("calendarId") Long calendarId, @Param("tenantId") Long tenantId);

    List<HolidayCalendar> selectTenantCalendars(@Param("tenantId") Long tenantId);

    List<HolidayDate> selectDatesByYear(@Param("tenantId") Long tenantId,
                                        @Param("calendarId") Long calendarId,
                                        @Param("yearNo") Integer yearNo);

    int saveDate(@Param("row") HolidayDate row);
}
