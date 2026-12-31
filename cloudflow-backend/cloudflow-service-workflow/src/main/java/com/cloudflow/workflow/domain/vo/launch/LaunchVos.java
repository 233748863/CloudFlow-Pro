package com.cloudflow.workflow.domain.vo.launch;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class LaunchVos {

    private LaunchVos() {
    }

    @Data
    public static class LaunchCatalogVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<CatalogCategoryVO> categories = new ArrayList<>();
        private List<CatalogProcessItemVO> items = new ArrayList<>();
        private List<DraftBriefVO> recentDrafts = new ArrayList<>();
        private List<String> favoriteDefinitionIds = new ArrayList<>();
        private List<String> recentDefinitionIds = new ArrayList<>();
    }

    @Data
    public static class CatalogCategoryVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long categoryId;
        private Long parentId;
        private String categoryCode;
        private String categoryName;
        private String icon;
        private Integer sortOrder;
        private int processCount;
        private List<CatalogCategoryVO> children = new ArrayList<>();
    }

    @Data
    public static class CatalogProcessItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String activeVersionId;
        private String processKey;
        private String processName;
        private Long categoryId;
        private String categoryName;
        private String businessType;
        private String businessModule;
        private String icon;
        private String description;
        private List<String> tags = new ArrayList<>();
        private Long avgDurationMs;
        private boolean favorite;
        private String formId;
    }

    @Data
    public static class DraftBriefVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String draftId;
        private String definitionId;
        private String processKey;
        private String processName;
        private String title;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime lastSavedAt;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime expireAt;
    }

    @Data
    public static class LaunchWorkspaceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String definitionVersionId;
        private String processKey;
        private String processName;
        private String defaultTitle;
        private String formId;
        private Integer formVersionNo;
        private FormSchemaDsl formSchema;
        private Map<String, ApprovalVos.FieldPermissionVO> fieldPermissions = new LinkedHashMap<>();
        private List<InitiatorSelectNodeVO> initiatorSelectNodes = new ArrayList<>();
        private Boolean allowExtraCc;
        private DraftDetailVO draft;
    }

    @Data
    public static class InitiatorSelectNodeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String nodeName;
        private String candidateType;
        private List<Long> candidateIds = new ArrayList<>();
        private Integer min;
        private Integer max;
    }

    @Data
    public static class DraftDetailVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String draftId;
        private String title;
        private Map<String, Object> formData = new LinkedHashMap<>();
        private Map<String, List<Long>> nodeAssignees = new LinkedHashMap<>();
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime lastSavedAt;
    }

    @Data
    public static class RoutePreviewVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<PreviewNodeVO> steps = new ArrayList<>();
        private List<String> warnings = new ArrayList<>();
        private boolean valid = true;
    }

    @Data
    public static class PreviewNodeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String nodeName;
        private String nodeType;
        private String signMode;
        private String approverSource;
        private boolean initiatorSelectRequired;
        private boolean skippedByDedup;
        private String skipReason;
        private String conditionMatchedLabel;
        private List<PreviewAssigneeVO> assignees = new ArrayList<>();
    }

    @Data
    public static class PreviewAssigneeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private String deptName;
        private String avatar;
    }
}
