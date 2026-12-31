package com.cloudflow.workflow.domain.dto.launch;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class LaunchDtos {

    private LaunchDtos() {
    }

    @Data
    public static class RoutePreviewReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String definitionVersionId;
        private Map<String, Object> formData;
        private Map<String, List<Long>> nodeAssignees;
        private Long startUserId;
    }

    @Data
    public static class LaunchSubmitReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String draftId;
        private String title;
        private String priority = "NORMAL";
        private Map<String, Object> formData;
        private Map<String, List<Long>> nodeAssignees;
        private List<Long> extraCcUserIds;
    }

    @Data
    public static class DraftSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String draftId;
        private String definitionId;
        private String title;
        private Map<String, Object> formData;
        private Map<String, List<Long>> nodeAssignees;
    }

    @Data
    public static class LegacyStartReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long tenantId;
        private String processDefKey;
        private String processKey;
        private String businessKey;
        private String title;
        private Long startUserId;
        private String startUserName;
        private Map<String, Object> variables;
        private Map<String, List<Long>> nodeAssignees;
    }
}
