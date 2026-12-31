package com.cloudflow.workflow.domain.vo.designer;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

public final class DesignerVos {

    private DesignerVos() {
    }

    @Data
    public static class DesignerLoadVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String versionId;
        private Integer versionNo;
        private String semanticVersion;
        private String processKey;
        private String processName;
        private Long categoryId;
        private String businessType;
        private String icon;
        private String description;
        private List<String> tags = new ArrayList<>();
        private String status;
        private String startPermType;
        private List<Long> startPermTargets = new ArrayList<>();
        private String formId;
        private String formName;
        private Integer formVersionNo;
        private FormSchemaDsl formSchema;
        private WorkflowGraphDsl graph;
        private List<DesignerDtos.NodeFieldPermissionItem> fieldPermissions = new ArrayList<>();
        private List<BusinessTypeOptionVO> businessTypes = new ArrayList<>();
    }

    @Data
    public static class BusinessTypeOptionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String code;
        private String module;
        private String displayName;
    }

    @Data
    public static class ValidationResultVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean valid;
        private boolean simpleModeCompatible;
        private List<ValidationIssueVO> errors = new ArrayList<>();
        private List<ValidationIssueVO> warnings = new ArrayList<>();
    }

    @Data
    public static class ValidationIssueVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String code;
        private String nodeId;
        private String edgeId;
        private String message;
    }

    @Data
    public static class SimulationResultVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean passed;
        private String endStatus;
        private List<String> visitedNodeIds = new ArrayList<>();
        private List<String> visitedEdgeIds = new ArrayList<>();
        private List<SimulationStepVO> steps = new ArrayList<>();
        private List<String> warnings = new ArrayList<>();
    }

    @Data
    public static class SimulationStepVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private int stepOrder;
        private String nodeId;
        private String nodeName;
        private String nodeType;
        private String outcome;
        private String detail;
        private List<String> assigneeNames = new ArrayList<>();
    }

    @Data
    public static class PublishResultVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String versionId;
        private Integer versionNo;
        private String semanticVersion;
        private String modelDigest;
    }
}
