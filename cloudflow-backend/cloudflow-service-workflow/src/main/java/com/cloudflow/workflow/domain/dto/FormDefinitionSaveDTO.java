package com.cloudflow.workflow.domain.dto;

import com.cloudflow.workflow.domain.WfFormDefinition;
import java.io.Serializable;
import lombok.Data;

/**
 * 表单定义保存请求 DTO。
 */
@Data
public class FormDefinitionSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String formId;
    private String formName;
    private String formKey;
    private String formSchema;
    private String status;
    private Integer versionLock;
    private String changeLog;

    public WfFormDefinition toEntity() {
        WfFormDefinition entity = new WfFormDefinition();
        entity.setFormId(this.formId);
        entity.setFormName(this.formName);
        entity.setFormKey(this.formKey);
        entity.setFormSchema(this.formSchema);
        entity.setStatus(this.status);
        entity.setVersionLock(this.versionLock);
        entity.setChangeLog(this.changeLog);
        return entity;
    }
}
