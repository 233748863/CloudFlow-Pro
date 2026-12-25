package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfFormDefinition;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 表单定义视图（强类型 VO，统一唯一标准字段 formSchema）。
 */
@Data
public class FormDefinitionVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String formId;
    private String formName;
    private String formKey;
    private String formSchema;
    private String status;
    private Integer version;
    private Integer versionLock;
    private Integer isLatest;
    private String checksum;
    private String changeLog;
    private String changeType;
    private Integer isRollback;
    private Integer rollbackFromVersion;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static FormDefinitionVO from(WfFormDefinition entity) {
        if (entity == null) {
            return null;
        }
        FormDefinitionVO vo = new FormDefinitionVO();
        vo.setId(entity.getId());
        vo.setFormId(entity.getFormId());
        vo.setFormName(entity.getFormName());
        vo.setFormKey(entity.getFormKey());
        vo.setFormSchema(entity.getFormSchema());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setVersionLock(entity.getVersionLock());
        vo.setIsLatest(entity.getIsLatest());
        vo.setChecksum(entity.getChecksum());
        vo.setChangeLog(entity.getChangeLog());
        vo.setChangeType(entity.getChangeType());
        vo.setIsRollback(entity.getIsRollback());
        vo.setRollbackFromVersion(entity.getRollbackFromVersion());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}
