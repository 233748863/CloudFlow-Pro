package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程/表单写操作标准结果视图（替代 R<?>）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowActionResultVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String instanceId;
    private String processKey;
    private String status;
    private Integer version;
    private Integer versionLock;
    private Integer deletedTasks;
    private String reason;
    private String message;
}
