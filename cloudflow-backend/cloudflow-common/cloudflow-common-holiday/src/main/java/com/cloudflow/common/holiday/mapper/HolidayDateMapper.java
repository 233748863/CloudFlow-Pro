package com.cloudflow.common.holiday.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.common.holiday.domain.HolidayDate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface HolidayDateMapper extends BaseMapper<HolidayDate> {
    List<HolidayDate> selectCalendarYear(@Param("tenantId") Long tenantId, @Param("calendarId") Long calendarId,
                                        @Param("year") int year);

    long countActiveByCalendar(@Param("tenantId") Long tenantId, @Param("calendarId") Long calendarId);

    int softDeleteByCalendarAndYear(@Param("tenantId") Long tenantId,
                                    @Param("calendarId") Long calendarId,
                                    @Param("yearNo") Integer yearNo);

    List<HolidayDate> selectActiveByIdsAndTenant(@Param("dateIds") Collection<Long> dateIds,
                                                 @Param("tenantId") Long tenantId);

    int softDeleteByIdsAndTenant(@Param("dateIds") Collection<Long> dateIds,
                                 @Param("tenantId") Long tenantId);
}
