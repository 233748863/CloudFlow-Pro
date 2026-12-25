package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程定义视图（强类型 VO，隔离 @TableName 实体）。
 */
@Data
public class ProcessDefinitionVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processName;
    private String processKey;
    private Integer version;
    private String formId;
    private String modelJson;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String startPermissionType;
    private String startPermissionValue;
    private Long categoryId;
    private String category;
    private String tags;
    private Integer versionLock;
    private Integer isLatest;
    private String templateId;
    private String currentVersion;
    private String changeLog;
    private String changeType;
    private String checksum;
    private Integer isRollback;
    private String rollbackFromVersion;
    private Integer isArchived;
    private String description;
    private Long deptId;
    private String createBy;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ProcessDefinitionVO from(WfProcessDefinition entity) {
        if (entity == null) {
            return null;
        }
        ProcessDefinitionVO vo = new ProcessDefinitionVO();
        vo.setDefinitionId(entity.getDefinitionId());
        vo.setProcessName(entity.getProcessName());
        vo.setProcessKey(entity.getProcessKey());
        vo.setVersion(entity.getVersion());
        vo.setFormId(entity.getFormId());
        vo.setModelJson(entity.getModelJson());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setStartPermissionType(entity.getStartPermissionType());
        vo.setStartPermissionValue(entity.getStartPermissionValue());
        vo.setCategoryId(entity.getCategoryId());
        vo.setCategory(entity.getCategory());
        vo.setTags(entity.getTags());
        vo.setVersionLock(entity.getVersionLock());
        vo.setIsLatest(entity.getIsLatest());
        vo.setTemplateId(entity.getTemplateId());
        vo.setCurrentVersion(entity.getCurrentVersion());
        vo.setChangeLog(entity.getChangeLog());
        vo.setChangeType(entity.getChangeType());
        vo.setChecksum(entity.getChecksum());
        vo.setIsRollback(entity.getIsRollback());
        vo.setRollbackFromVersion(entity.getRollbackFromVersion());
        vo.setIsArchived(entity.getIsArchived());
        vo.setDescription(entity.getDescription());
        vo.setDeptId(entity.getDeptId());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
