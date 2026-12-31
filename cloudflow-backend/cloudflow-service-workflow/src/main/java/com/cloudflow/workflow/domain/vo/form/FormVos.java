package com.cloudflow.workflow.domain.vo.form;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class FormVos {

    private FormVos() {
    }

    @Data
    public static class FormSummaryStatsVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private long totalCount;
        private long publishedCount;
        private long draftCount;
        private long referencedCount;
    }

    @Data
    public static class FormItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String formId;
        private String formKey;
        private String formName;
        private Long categoryId;
        private String categoryName;
        private String description;
        private Integer latestVersionNo;
        private Integer publishedVersionNo;
        private String status;
        private long processRefCount;
        private long submissionCount;
        private String createBy;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class FormDetailVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private FormItemVO meta;
        private FormSchemaDsl schema;
        private String schemaDigest;
    }

    @Data
    public static class FormVersionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String formVersionId;
        private String formId;
        private Integer versionNo;
        private String schemaDigest;
        private String changeLog;
        private Boolean isRollback;
        private Integer rollbackFromVer;
        private String createBy;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }

    @Data
    public static class FormVersionDiffVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer fromVersionNo;
        private Integer toVersionNo;
        private List<FormFieldDiffVO> diffs = new ArrayList<>();
    }

    @Data
    public static class FormFieldDiffVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fieldId;
        private String label;
        private String changeType;
        private String beforeSummary;
        private String afterSummary;
    }

    @Data
    public static class ReferenceOptionVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String value;
        private String label;
        private String subLabel;
        private String status;
        private Boolean exclusiveLocked;
        private List<ReferenceOptionVO> children = new ArrayList<>();
    }

    @Data
    public static class CalcDurationVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private BigDecimal days;
        private BigDecimal hours;
        private int workdayCount;
        private int holidaySkippedCount;
    }

    @Data
    public static class LinkageResolveVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Map<String, Object> resolvedValues = new LinkedHashMap<>();
    }

    @Data
    public static class SubTableParseVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private int totalRows;
        private int validRows;
        private List<Map<String, Object>> rows = new ArrayList<>();
        private List<String> errors = new ArrayList<>();
    }

    @Data
    public static class FormLedgerColumnVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fieldId;
        private String label;
        private String type;
    }

    @Data
    public static class FormLedgerRowVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String processNo;
        private String title;
        private String status;
        private String startUserName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        private Map<String, Object> values = new LinkedHashMap<>();
    }

    @Data
    public static class FormLedgerResponseVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String formId;
        private String formName;
        private List<FormLedgerColumnVO> columns = new ArrayList<>();
        private List<FormLedgerRowVO> items = new ArrayList<>();
        private long total;
        private int pageNum;
        private int pageSize;
    }

    @Data
    public static class FormFileMetaVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fileId;
        private String fileName;
        private Long size;
        private String extension;
        private String url;
    }
}
