package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.monitor.ProcessMonitor;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程运行监控记录视图。
 */
@Data
public class ProcessMonitorVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String instanceId;
    private String processDefId;
    private String processDefKey;
    private String processDefName;
    private String businessKey;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
    private Long duration;
    private Integer nodeCount;
    private Integer taskCount;
    private Long startUserId;
    private String startUserName;
    private String errorMessage;

    public static ProcessMonitorVO from(ProcessMonitor entity) {
        if (entity == null) {
            return null;
        }
        ProcessMonitorVO vo = new ProcessMonitorVO();
        vo.setId(entity.getId());
        vo.setInstanceId(entity.getInstanceId());
        vo.setProcessDefId(entity.getProcessDefId());
        vo.setProcessDefKey(entity.getProcessDefKey());
        vo.setProcessDefName(entity.getProcessDefName());
        vo.setBusinessKey(entity.getBusinessKey());
        vo.setStatus(entity.getStatus());
        vo.setStartTime(entity.getStartTime());
        vo.setEndTime(entity.getEndTime());
        vo.setDuration(entity.getDuration());
        vo.setNodeCount(entity.getNodeCount());
        vo.setTaskCount(entity.getTaskCount());
        vo.setStartUserId(entity.getStartUserId());
        vo.setStartUserName(entity.getStartUserName());
        vo.setErrorMessage(entity.getErrorMessage());
        return vo;
    }
}
