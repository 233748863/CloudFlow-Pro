package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.SysScheduleEvent;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个人日程与日历事件服务接口
 */
public interface ISysScheduleService extends IService<SysScheduleEvent> {

    /**
     * 创建日程
     */
    boolean createEvent(SysScheduleEvent event);

    /**
     * 更新日程
     */
    boolean updateEvent(SysScheduleEvent event);

    /**
     * 获取我的日程
     */
    List<SysScheduleEvent> getMyEvents(Long userId, String startDateStr, String endDateStr);

    /**
     * 检查会议室时段冲突
     */
    boolean checkConflict(Long roomId, LocalDateTime start, LocalDateTime end);

    /**
     * 检查会议室时段冲突（排除指定事件自身）
     */
    boolean checkConflictExcluding(Long roomId, LocalDateTime start, LocalDateTime end, Long excludeEventId);

    /**
     * 取消日程/预订
     */
    boolean cancelBooking(Long eventId, Long userId, Integer version, String reason);
}
