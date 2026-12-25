package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.monitor.TimeoutAlert;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 超时告警视图。
 */
@Data
public class TimeoutAlertVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String alertType;
    private String targetId;
    private String targetName;
    private String timeoutLevel;
    private Long timeoutDuration;
    private Long threshold;
    private Long assigneeId;
    private String assigneeName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime alertTime;
    private String notificationSent;
    private String escalated;
    private Long escalatedToId;
    private String escalatedToName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime escalatedTime;
    private String resolved;
    private Long resolvedById;
    private String resolvedByName;
    private String resolveNote;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolveTime;

    public static TimeoutAlertVO from(TimeoutAlert entity) {
        if (entity == null) {
            return null;
        }
        TimeoutAlertVO vo = new TimeoutAlertVO();
        vo.setId(entity.getId());
        vo.setAlertType(entity.getAlertType());
        vo.setTargetId(entity.getTargetId());
        vo.setTargetName(entity.getTargetName());
        vo.setTimeoutLevel(entity.getTimeoutLevel());
        vo.setTimeoutDuration(entity.getTimeoutDuration());
        vo.setThreshold(entity.getThreshold());
        vo.setAssigneeId(entity.getAssigneeId());
        vo.setAssigneeName(entity.getAssigneeName());
        vo.setAlertTime(entity.getAlertTime());
        vo.setNotificationSent(entity.getNotificationSent());
        vo.setEscalated(entity.getEscalated());
        vo.setEscalatedToId(entity.getEscalatedToId());
        vo.setEscalatedToName(entity.getEscalatedToName());
        vo.setEscalatedTime(entity.getEscalatedTime());
        vo.setResolved(entity.getResolved());
        vo.setResolvedById(entity.getResolvedById());
        vo.setResolvedByName(entity.getResolvedByName());
        vo.setResolveNote(entity.getResolveNote());
        vo.setResolveTime(entity.getResolveTime());
        return vo;
    }
}
