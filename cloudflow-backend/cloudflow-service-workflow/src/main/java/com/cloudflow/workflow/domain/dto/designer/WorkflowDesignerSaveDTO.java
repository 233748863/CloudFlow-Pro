package com.cloudflow.workflow.domain.dto.designer;

import com.cloudflow.workflow.domain.dto.FieldPermissionDTO;
import com.cloudflow.workflow.domain.dto.ProcessDefinitionSaveDTO;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 流程设计器原子保存请求 DTO（POST /designer-views/save）。
 */
@Data
public class WorkflowDesignerSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private ProcessDefinitionSaveDTO definition;
    private List<FieldPermissionDTO> fieldPermissions;
    private boolean deployImmediately;
}
