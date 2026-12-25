package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 任务列表与详情富化视图（强类型 VO，严格隔离 @TableName 实体 WfTask）。
 */
@Data
public class WfTaskVO implements Serializable {
    private static final long serialVersionUID = 1L;

    // 物理字段镜像
    private String taskId;
    private Long tenantId;
    private String instanceId;
    private String nodeKey;
    private String nodeName;
    private Long assignee;
    private String assigneeName;
    private Long proxyUserId;
    private String agentSettingId;
    private String candidateRoles;
    private String taskType;
    private String taskKind;
    private String parentTaskId;
    private String countersignGroupId;
    private String status;
    private Integer version;
    private String priority;
    private Integer isTimeout;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextCheckTime;

    // 富化展示字段（原 @TableField(exist = false) 已从 WfTask 物理实体彻底剥离）
    private String processDefKey;
    private String processName;
    private String formId;
    private String startUserId;
    private String startUserName;
    private String instanceTitle;
    private Map<String, Object> variables;
    private Boolean isRead;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readTime;

    private Map<String, Boolean> nodePermissions;
    private String rejectStrategy;
    private String rejectToNodeKey;
    private List<String> buttonPermissions;
    private Boolean allowEdit;
    private String agentMode;

    // 已办历史归属字段
    private String historyId;
    private Long operatorId;
    private String operatorName;
    private Long onBehalfOfUserId;
    private String onBehalfOfUserName;
    private Boolean canWithdraw;

    // 流程步骤概览
    private Integer totalSteps;
    private Integer currentStepIndex;
    private String previousNodeName;
    private String previousOperatorName;
    private String nextNodeName;
    private String nextAssigneeName;
    private List<Map<String, Object>> stepsDetail;

    public static WfTaskVO fromEntity(WfTask entity) {
        WfTaskVO vo = new WfTaskVO();
        if (entity == null) {
            return vo;
        }
        vo.setTaskId(entity.getTaskId());
        vo.setTenantId(entity.getTenantId());
        vo.setInstanceId(entity.getInstanceId());
        vo.setNodeKey(entity.getNodeKey());
        vo.setNodeName(entity.getNodeName());
        vo.setAssignee(entity.getAssignee());
        vo.setAssigneeName(entity.getAssigneeName());
        vo.setProxyUserId(entity.getProxyUserId());
        vo.setAgentSettingId(entity.getAgentSettingId());
        vo.setCandidateRoles(entity.getCandidateRoles());
        vo.setTaskType(entity.getTaskType());
        vo.setTaskKind(entity.getTaskKind());
        vo.setParentTaskId(entity.getParentTaskId());
        vo.setCountersignGroupId(entity.getCountersignGroupId());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setPriority(entity.getPriority());
        vo.setIsTimeout(entity.getIsTimeout());
        vo.setCreateTime(entity.getCreateTime());
        vo.setDueTime(entity.getDueTime());
        vo.setNextCheckTime(entity.getNextCheckTime());
        return vo;
    }
}
