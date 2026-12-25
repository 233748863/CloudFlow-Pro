package com.cloudflow.workflow.domain.dto;

import com.cloudflow.workflow.domain.WfProcessDefinition;
import java.io.Serializable;
import lombok.Data;

/**
 * 流程定义保存请求 DTO。
 */
@Data
public class ProcessDefinitionSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processName;
    private String processKey;
    private Integer version;
    private String formId;
    private String modelJson;
    private String status;
    private String startPermissionType;
    private String startPermissionValue;
    private Long categoryId;
    private String category;
    private String tags;
    private Integer versionLock;
    private String templateId;
    private String changeLog;
    private String changeType;
    private String description;

    public WfProcessDefinition toEntity() {
        WfProcessDefinition entity = new WfProcessDefinition();
        entity.setDefinitionId(this.definitionId);
        entity.setProcessName(this.processName);
        entity.setProcessKey(this.processKey);
        entity.setVersion(this.version);
        entity.setFormId(this.formId);
        entity.setModelJson(this.modelJson);
        entity.setStatus(this.status);
        entity.setStartPermissionType(this.startPermissionType);
        entity.setStartPermissionValue(this.startPermissionValue);
        entity.setCategoryId(this.categoryId);
        entity.setCategory(this.category);
        entity.setTags(this.tags);
        entity.setVersionLock(this.versionLock);
        entity.setTemplateId(this.templateId);
        entity.setChangeLog(this.changeLog);
        entity.setChangeType(this.changeType);
        entity.setDescription(this.description);
        return entity;
    }
}
