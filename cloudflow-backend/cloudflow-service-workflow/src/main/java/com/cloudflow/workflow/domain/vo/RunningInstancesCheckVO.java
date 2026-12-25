package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程运行实例存在性检查视图。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RunningInstancesCheckVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String workflowId;
    private boolean hasRunningInstances;
}
