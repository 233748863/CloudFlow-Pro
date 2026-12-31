package com.cloudflow.workflow.domain.dto.designer;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class DesignerDtos {

    private DesignerDtos() {
    }

    @Data
    public static class DesignerSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String processKey;
        private String processName;
        private Long categoryId;
        private String businessType;
        private String icon;
        private String description;
        private List<String> tags;
        private String startPermType;
        private List<Long> startPermTargets;
        private String formId;
        private WorkflowGraphDsl graph;
        private List<NodeFieldPermissionItem> fieldPermissions = new ArrayList<>();
    }

    @Data
    public static class DesignerPublishReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String semanticVersion;
        private String changeType = "minor";
        private String changeLog;
        private DesignerSaveReq draftPayload;
    }

    @Data
    public static class NodeFieldPermissionItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String fieldId;
        private boolean visible = true;
        private boolean editable = false;
        private Boolean required;
        private String maskRule = "NONE";
    }

    @Data
    public static class ValidateGraphReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private WorkflowGraphDsl graph;
        private String formId;
    }

    @Data
    public static class SimulateReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private WorkflowGraphDsl graph;
        private Long startUserId;
        private Map<String, Object> formData;
        private Map<String, List<Long>> nodeAssignees;
    }
}
