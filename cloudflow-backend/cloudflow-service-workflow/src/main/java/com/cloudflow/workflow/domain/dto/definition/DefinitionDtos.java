package com.cloudflow.workflow.domain.dto.definition;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class DefinitionDtos {

    private DefinitionDtos() {
    }

    @Data
    public static class CategorySaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long parentId = 0L;
        private String categoryCode;
        private String categoryName;
        private String icon;
        private Integer sortOrder = 0;
        private String status = "ACTIVE";
        private String remark;
    }

    @Data
    public static class DefinitionQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long categoryId;
        private String status;
        private String businessType;
        private String keyword;
        private Boolean archivedOnly;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    @Data
    public static class DefinitionSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String processKey;
        private String processName;
        private Long categoryId;
        private String businessType;
        private String icon;
        private String description;
        private List<String> tags;
        private String startPermType = "ALL";
        private List<Long> startPermTargets;
        private String formId;
    }

    @Data
    public static class DefinitionStatusReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String status;
    }

    @Data
    public static class RollbackReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer targetVersionNo;
        private String changeLog;
    }

    @Data
    public static class HotMigrateAnalyzeReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer fromVersionNo;
        private Integer toVersionNo;
    }

    @Data
    public static class HotMigrateExecuteReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer fromVersionNo;
        private Integer toVersionNo;
        /** COMPATIBLE / FORCE_REMAP / RESTART */
        private String migrationMode = "COMPATIBLE";
        private Map<String, String> nodeMapping;
        private List<String> instanceIds;
    }

    @Data
    public static class TemplateSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long categoryId;
        private String name;
        private String description;
        private String icon;
        private List<String> tags;
        private WorkflowGraphDsl graph;
        private FormSchemaDsl formSchema;
        private String status = "ACTIVE";
    }

    @Data
    public static class TemplateInstallReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String processName;
        private String processKey;
        private Long categoryId;
        private String businessType;
        private Boolean cloneForm = Boolean.TRUE;
    }

    @Data
    public static class SaveAsTemplateReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String name;
        private String description;
        private Long categoryId;
        private String icon;
        private List<String> tags;
    }

    @Data
    public static class PackageImportReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String packageJson;
        /** SKIP / OVERWRITE / RENAME */
        private String conflictStrategy = "SKIP";
        private Long targetCategoryId;
    }
}
