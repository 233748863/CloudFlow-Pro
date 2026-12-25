package com.cloudflow.workflow.domain.vo.launch;

import com.cloudflow.workflow.domain.vo.DraftDetailVO;
import com.cloudflow.workflow.domain.vo.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.StartAssigneeNodeVO;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 发起流程工作台单接口聚合视图 VO（GET /launch-views/{definitionId}?draftId=）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowLaunchWorkspaceVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processDefKey;
    private String processName;
    private String description;
    private Integer version;
    private String formId;
    private String formName;
    private Integer formVersion;
    private JsonNode fields;
    private List<FieldPermissionVO> fieldPermissions;
    private List<StartAssigneeNodeVO> assigneeNodes;
    private String contextHash;
    private DraftDetailVO draft;
}
