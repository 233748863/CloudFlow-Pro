package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 节假日全年视图（单接口返回 365/366 天类型与法定假日明细）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HolidayYearViewVO {
    private HolidayCalendarVO calendar;
    private Integer year;
    private List<DayTypeVO> days;
    private List<SysHolidayDateVO> overrides;
}
