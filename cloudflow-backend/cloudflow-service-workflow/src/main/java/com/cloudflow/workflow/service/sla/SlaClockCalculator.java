package com.cloudflow.workflow.service.sla;

import com.cloudflow.common.holiday.api.HolidayCalendarService;
import com.cloudflow.workflow.domain.vo.form.FormVos.CalcDurationVO;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * SLA 截止时间与表单工作日历时长计算器（接入平台 HolidayCalendarService，支持 WORKDAY / NATURAL 双模式）。
 */
@Slf4j
@Service
public class SlaClockCalculator {

    private static final int WORK_MINUTES_PER_DAY = 480;

    @Autowired(required = false)
    private HolidayCalendarService holidayCalendarService;

    /**
     * 计算任务或定时的精确截止时间。
     */
    public LocalDateTime calculateDueTime(LocalDateTime startTime, int durationMinutes,
                                          String calendarMode, Long employeeOrUserId) {
        LocalDateTime base = startTime != null ? startTime : LocalDateTime.now();
        if (durationMinutes <= 0) {
            return base;
        }
        if (!"WORKDAY".equalsIgnoreCase(calendarMode)) {
            return base.plusMinutes(durationMinutes);
        }
        int workdays = durationMinutes / WORK_MINUTES_PER_DAY;
        int remainMinutes = durationMinutes % WORK_MINUTES_PER_DAY;
        LocalDate targetDate = advanceWorkdays(base.toLocalDate(), workdays, employeeOrUserId);
        return LocalDateTime.of(targetDate, base.toLocalTime()).plusMinutes(remainMinutes);
    }

    /**
     * 计算起止区间真实天数与工时（剔除周末与法定节假日）。
     */
    public CalcDurationVO calculateDuration(LocalDateTime start, LocalDateTime end,
                                            String granularity, boolean useHolidayCalendar, Long employeeId) {
        CalcDurationVO vo = new CalcDurationVO();
        if (start == null || end == null || end.isBefore(start)) {
            vo.setDays(BigDecimal.ZERO);
            vo.setHours(BigDecimal.ZERO);
            return vo;
        }

        if (!useHolidayCalendar) {
            long totalMinutes = Duration.between(start, end).toMinutes();
            BigDecimal hours = BigDecimal.valueOf(totalMinutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
            BigDecimal days = computeDaysFromGranularity(start, end, hours, granularity, false, null);
            vo.setDays(days);
            vo.setHours(hours);
            vo.setWorkdayCount(Math.max(1, days.intValue()));
            vo.setHolidaySkippedCount(0);
            return vo;
        }

        int totalDays = 0;
        int workdays = 0;
        int holidays = 0;
        LocalDate cursor = start.toLocalDate();
        LocalDate endDate = end.toLocalDate();
        while (!cursor.isAfter(endDate)) {
            totalDays++;
            if (isWorkdaySafe(cursor, employeeId)) {
                workdays++;
            } else {
                holidays++;
            }
            cursor = cursor.plusDays(1);
        }

        BigDecimal days;
        BigDecimal hours;
        if ("HOUR".equalsIgnoreCase(granularity)) {
            long workMins = calcWorkMinutesSafe(start, end, employeeId, workdays);
            hours = BigDecimal.valueOf(workMins).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
            days = hours.divide(BigDecimal.valueOf(8), 2, RoundingMode.HALF_UP);
        } else if ("HALF_DAY".equalsIgnoreCase(granularity)) {
            BigDecimal raw = BigDecimal.valueOf(workdays);
            if (workdays > 0 && start.getHour() >= 12 && isWorkdaySafe(start.toLocalDate(), employeeId)) {
                raw = raw.subtract(new BigDecimal("0.5"));
            }
            if (workdays > 0 && end.getHour() < 12 && isWorkdaySafe(end.toLocalDate(), employeeId)) {
                raw = raw.subtract(new BigDecimal("0.5"));
            }
            days = raw.max(BigDecimal.ZERO);
            hours = days.multiply(BigDecimal.valueOf(8));
        } else {
            days = BigDecimal.valueOf(workdays);
            hours = days.multiply(BigDecimal.valueOf(8));
        }

        vo.setDays(days.setScale(2, RoundingMode.HALF_UP));
        vo.setHours(hours.setScale(2, RoundingMode.HALF_UP));
        vo.setWorkdayCount(workdays);
        vo.setHolidaySkippedCount(Math.max(0, totalDays - workdays));
        return vo;
    }

    private LocalDate advanceWorkdays(LocalDate startDate, int workdaysToAdd, Long employeeId) {
        if (workdaysToAdd <= 0) {
            return startDate;
        }
        LocalDate cursor = startDate;
        int added = 0;
        int safety = 0;
        while (added < workdaysToAdd && safety < 3660) {
            cursor = cursor.plusDays(1);
            safety++;
            if (isWorkdaySafe(cursor, employeeId)) {
                added++;
            }
        }
        return cursor;
    }

    private boolean isWorkdaySafe(LocalDate date, Long employeeId) {
        if (holidayCalendarService != null) {
            try {
                Long calId = holidayCalendarService.resolveCalendarId(employeeId, date);
                return holidayCalendarService.isWorkday(calId, date);
            } catch (Exception ex) {
                log.debug("[SlaClock] 节假日日历回退周末规则 date={} err={}", date, ex.getMessage());
            }
        }
        DayOfWeek dow = date.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
    }

    private long calcWorkMinutesSafe(LocalDateTime start, LocalDateTime end, Long employeeId, int workdays) {
        if (holidayCalendarService != null) {
            try {
                Long calId = holidayCalendarService.resolveCalendarId(employeeId, start.toLocalDate());
                return holidayCalendarService.calcWorkMinutes(calId, start, end);
            } catch (Exception ignored) {
            }
        }
        if (start.toLocalDate().equals(end.toLocalDate())) {
            return workdays > 0 ? Math.min(WORK_MINUTES_PER_DAY, Duration.between(start, end).toMinutes()) : 0L;
        }
        return (long) workdays * WORK_MINUTES_PER_DAY;
    }

    private BigDecimal computeDaysFromGranularity(LocalDateTime start, LocalDateTime end,
                                                  BigDecimal hours, String granularity,
                                                  boolean holiday, Long employeeId) {
        if ("HOUR".equalsIgnoreCase(granularity)) {
            return hours.divide(BigDecimal.valueOf(8), 2, RoundingMode.HALF_UP);
        }
        long calendarDays = Duration.between(start.toLocalDate().atStartOfDay(), end.toLocalDate().atStartOfDay()).toDays() + 1L;
        BigDecimal days = BigDecimal.valueOf(calendarDays);
        if ("HALF_DAY".equalsIgnoreCase(granularity)) {
            if (start.getHour() >= 12) {
                days = days.subtract(new BigDecimal("0.5"));
            }
            if (end.getHour() < 12) {
                days = days.subtract(new BigDecimal("0.5"));
            }
        }
        return days.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
