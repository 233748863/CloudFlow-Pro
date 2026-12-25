package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.monitor.AnomalyAlert;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 异常告警视图。
 */
@Data
public class AnomalyAlertVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String instanceId;
    private String taskId;
    private String processDefKey;
    private String processName;
    private String nodeKey;
    private String nodeName;
    private String anomalyType;
    private String severity;
    private String errorMessage;
    private String stackTrace;
    private String resolved;
    private String resolveNote;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime alertTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolveTime;
    private String notificationSent;

    public static AnomalyAlertVO from(AnomalyAlert entity) {
        if (entity == null) {
            return null;
        }
        AnomalyAlertVO vo = new AnomalyAlertVO();
        vo.setId(entity.getId());
        vo.setInstanceId(entity.getInstanceId());
        vo.setTaskId(entity.getTaskId());
        vo.setProcessDefKey(entity.getProcessDefKey());
        vo.setProcessName(entity.getProcessName());
        vo.setNodeKey(entity.getNodeKey());
        vo.setNodeName(entity.getNodeName());
        vo.setAnomalyType(entity.getAnomalyType());
        vo.setSeverity(entity.getSeverity());
        vo.setErrorMessage(entity.getErrorMessage());
        vo.setStackTrace(entity.getStackTrace());
        vo.setResolved(entity.getResolved());
        vo.setResolveNote(entity.getResolveNote());
        vo.setAlertTime(entity.getAlertTime());
        vo.setResolveTime(entity.getResolveTime());
        vo.setNotificationSent(entity.getNotificationSent());
        return vo;
    }
}
