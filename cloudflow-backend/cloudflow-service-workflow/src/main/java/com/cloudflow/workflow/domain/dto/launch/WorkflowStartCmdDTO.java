package com.cloudflow.workflow.domain.dto.launch;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 发起流程工作台提交命令 DTO（POST /launch-views/start）。
 */
@Data
public class WorkflowStartCmdDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processDefKey;
    private String businessKey;
    private String draftId;
    private Integer expectedVersion;
    private Map<String, Object> variables;
    private Map<String, List<Long>> nodeAssignees;
}
