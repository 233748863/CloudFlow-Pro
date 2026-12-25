package com.cloudflow.workflow.domain.vo.designer;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程设计器原子保存结果 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDesignerSaveResultVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processKey;
    private Integer version;
    private boolean deployed;
    private int savedPermissionCount;
}
