package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfProcessInstance;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程实例视图（强类型 VO，隔离 @TableName 实体）。
 */
@Data
public class ProcessInstanceVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String instanceId;
    private String processDefKey;
    private Integer formVersion;
    private String definitionId;
    private String businessKey;
    private String title;
    private Integer version;
    private Long startUserId;
    private String startUserName;
    private String status;
    private Integer starterLeft;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
    private String formDataJson;
    private String variables;
    private String priority;
    private String processNo;
    private Long deptId;
    private String parentInstanceId;
    private String parentNodeKey;

    public static ProcessInstanceVO from(WfProcessInstance entity) {
        if (entity == null) {
            return null;
        }
        ProcessInstanceVO vo = new ProcessInstanceVO();
        vo.setInstanceId(entity.getInstanceId());
        vo.setProcessDefKey(entity.getProcessDefKey());
        vo.setFormVersion(entity.getFormVersion());
        vo.setDefinitionId(entity.getDefinitionId());
        vo.setBusinessKey(entity.getBusinessKey());
        vo.setTitle(entity.getTitle());
        vo.setVersion(entity.getVersion());
        vo.setStartUserId(entity.getStartUserId());
        vo.setStartUserName(entity.getStartUserName());
        vo.setStatus(entity.getStatus());
        vo.setStarterLeft(entity.getStarterLeft());
        vo.setStartTime(entity.getStartTime());
        vo.setEndTime(entity.getEndTime());
        vo.setFormDataJson(entity.getFormDataJson());
        vo.setVariables(entity.getVariables());
        vo.setPriority(entity.getPriority());
        vo.setProcessNo(entity.getProcessNo());
        vo.setDeptId(entity.getDeptId());
        vo.setParentInstanceId(entity.getParentInstanceId());
        vo.setParentNodeKey(entity.getParentNodeKey());
        return vo;
    }
}
