package com.cloudflow.workflow.domain.vo.definition;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

public final class DefinitionVos {

    private DefinitionVos() {
    }

    @Data
    public static class CategoryTreeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long categoryId;
        private Long parentId;
        private String ancestors;
        private String categoryCode;
        private String categoryName;
        private String icon;
        private Integer sortOrder;
        private String status;
        private String remark;
        private int definitionCount;
        private List<CategoryTreeVO> children = new ArrayList<>();
    }

    @Data
    public static class DefinitionItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String definitionId;
        private String processKey;
        private String processName;
        private Long categoryId;
        private String categoryName;
        private String businessType;
        private String businessTypeLabel;
        private String icon;
        private String description;
        private List<String> tags = new ArrayList<>();
        private String activeVersionId;
        private Integer activeVersionNo;
        private String semanticVersion;
        private String draftVersionId;
        private Boolean hasUnpublishedDraft;
        private String formId;
        private String formName;
        private String startPermType;
        private List<Long> startPermTargets = new ArrayList<>();
        private String status;
        private long runningInstanceCount;
        private String publishedByName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime publishedAt;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class DefinitionVersionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String versionId;
        private String definitionId;
        private Integer versionNo;
        private String semanticVersion;
        private String status;
        private String formId;
        private Integer formVersionNo;
        private String modelDigest;
        private String changeType;
        private String changeLog;
        private Boolean isRollback;
        private Integer rollbackFromVer;
        private String publishedByName;
        private long runningInstanceCount;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime publishedAt;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }

    @Data
    public static class VersionDiffVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer fromVersionNo;
        private Integer toVersionNo;
        private List<DiffEntryVO> nodeDiffs = new ArrayList<>();
        private List<DiffEntryVO> edgeDiffs = new ArrayList<>();
        private List<DiffEntryVO> permissionDiffs = new ArrayList<>();
        private List<DiffEntryVO> settingDiffs = new ArrayList<>();
    }

    @Data
    public static class DiffEntryVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String targetId;
        private String targetName;
        /** ADDED / REMOVED / MODIFIED */
        private String changeType;
        private String beforeSummary;
        private String afterSummary;
    }

    @Data
    public static class HotMigrateAnalyzeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer fromVersionNo;
        private Integer toVersionNo;
        private int totalRunning;
        private int compatibleCount;
        private int needRemapCount;
        private List<String> missingNodeKeys = new ArrayList<>();
        private List<TargetNodeOptionVO> targetNodes = new ArrayList<>();
        private List<MigratableInstanceVO> instances = new ArrayList<>();
    }

    @Data
    public static class TargetNodeOptionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String nodeKey;
        private String nodeName;
        private String nodeType;
    }

    @Data
    public static class MigratableInstanceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String processNo;
        private String title;
        private String currentNodeKeys;
        private String currentNodeNames;
        private boolean compatible;
        private String reason;
    }

    @Data
    public static class HotMigrationLogVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private String definitionId;
        private Integer fromVersionNo;
        private Integer toVersionNo;
        private String migrationMode;
        private Integer totalCount;
        private Integer migratedCount;
        private Integer skippedCount;
        private Integer failedCount;
        private String executedByName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime executedAt;
    }

    @Data
    public static class TemplateItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String templateId;
        private Long categoryId;
        private String categoryName;
        private String name;
        private String description;
        private String icon;
        private List<String> tags = new ArrayList<>();
        private Boolean isSystem;
        private Integer usageCount;
        private String status;
        private int nodeCount;
        private int fieldCount;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class TemplatePreviewVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private TemplateItemVO meta;
        private WorkflowGraphDsl graph;
        private FormSchemaDsl formSchema;
    }

    @Data
    public static class PackageExportVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String formatVersion = "2.1";
        private String exportedAt;
        private String packageJson;
        private int definitionCount;
        private int formCount;
    }

    @Data
    public static class PackageImportResultVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean valid;
        private int definitionCount;
        private int formCount;
        private int importedCount;
        private int skippedCount;
        private List<String> conflicts = new ArrayList<>();
        private List<String> errors = new ArrayList<>();
    }
}
