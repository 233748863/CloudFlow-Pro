package com.cloudflow.workflow.domain.vo.designer;

import com.cloudflow.workflow.domain.vo.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.FormDefinitionVO;
import com.cloudflow.workflow.domain.vo.ProcessCategoryVO;
import com.cloudflow.workflow.domain.vo.ProcessDefinitionVO;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程可视化设计器统一聚合视图 VO（GET /designer-views/{definitionId}）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDesignerViewVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private ProcessDefinitionVO definition;
    private FormDefinitionVO boundForm;
    private List<FieldPermissionVO> fieldPermissions;
    private List<ProcessCategoryVO> categories;
    private List<FormDefinitionVO> availableForms;
}
