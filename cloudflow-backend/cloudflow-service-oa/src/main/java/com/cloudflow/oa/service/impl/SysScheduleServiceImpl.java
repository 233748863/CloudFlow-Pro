package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.oa.domain.SysScheduleEvent;
import com.cloudflow.oa.domain.dto.MeetingCommands;
import com.cloudflow.oa.mapper.SysScheduleEventMapper;
import com.cloudflow.oa.service.ISysScheduleService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

/**
 * 个人日程服务实现（已剥离旧会议室预订/统计遗留方法）
 */
@Service
public class SysScheduleServiceImpl extends ServiceImpl<SysScheduleEventMapper, SysScheduleEvent> implements ISysScheduleService {

    private static final String WORKPLACE_SUMMARY_CACHE = "oa_workplace_summary_core#60s";
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_ONLY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private OaMeetingBookingService meetings;

    @Autowired
    private OaMeetingQueryService meetingQueries;

    @Override
    @Transactional
    @CacheEvict(cacheNames = WORKPLACE_SUMMARY_CACHE, allEntries = true)
    public boolean createEvent(SysScheduleEvent event) {
        BeanUtils.copyProperties(meetings.createLegacy(event), event);
        return true;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = WORKPLACE_SUMMARY_CACHE, allEntries = true)
    @Audit(name = "更新日程", highRisk = true)
    public boolean updateEvent(SysScheduleEvent event) {
        BeanUtils.copyProperties(meetings.updateLegacy(event), event);
        return true;
    }

    @Override
    public List<SysScheduleEvent> getMyEvents(Long userId, String startDateStr, String endDateStr) {
        LocalDateTime start = StringUtils.hasText(startDateStr) ? parseDate(startDateStr) : LocalDateTime.now();
        LocalDateTime end;
        if (StringUtils.hasText(endDateStr)) {
            end = parseDate(endDateStr);
            if (!endDateStr.contains("T") && !endDateStr.contains(" ")) {
                end = end.plusDays(1);
            }
        } else {
            end = LocalDateTime.now().plusDays(30);
        }
        return baseMapper.getMyEvents(userId, start, end);
    }

    @Override
    public boolean checkConflict(Long roomId, LocalDateTime start, LocalDateTime end) {
        return meetingQueries.conflict(roomId, start, end, null);
    }

    @Override
    public boolean checkConflictExcluding(Long roomId, LocalDateTime start, LocalDateTime end, Long excludeEventId) {
        return meetingQueries.conflict(roomId, start, end, excludeEventId);
    }

    @Override
    @CacheEvict(cacheNames = WORKPLACE_SUMMARY_CACHE, allEntries = true)
    @Audit(name = "取消日程预订", highRisk = true)
    public boolean cancelBooking(Long eventId, Long userId, Integer version, String reason) {
        if (!Objects.equals(userId, OaMeetingAccess.userId())) {
            throw new ServiceException("不可代他人取消预约", 403);
        }
        meetings.cancel(eventId, new MeetingCommands.Change(version, reason, "CANCELLED"));
        return true;
    }

    private LocalDateTime parseDate(String dateStr) {
        try {
            if (dateStr.contains("T")) {
                Instant instant = Instant.parse(dateStr);
                return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
            }
            if (dateStr.contains(" ")) {
                return LocalDateTime.parse(dateStr, DTF);
            }
            LocalDate ld = LocalDate.parse(dateStr, DATE_ONLY);
            return ld.atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new ServiceException("日期格式错误，支持的格式: ISO 8601, yyyy-MM-dd HH:mm:ss, yyyy-MM-dd");
        }
    }
}
