package com.cloudflow.workflow.domain.dsl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 前后端同构标准 FormSchemaDSL v2 强类型协议（覆盖 42 类控件、容器嵌套、子表导入、数据联动与跨字段校验）。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FormSchemaDsl implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer schemaVersion = 2;
    private FormLayout layout = new FormLayout();
    private List<FormItemDef> items = new ArrayList<>();
    private List<CrossFieldValidation> crossFieldValidations = new ArrayList<>();

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FormLayout implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer columns = 24;
        private String labelPosition = "TOP";
        private Integer gutter = 16;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FormItemDef implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String type;
        private String label;
        private String placeholder;
        private String helpText;
        private Object defaultValue;
        private Integer span = 24;
        private Boolean required = Boolean.FALSE;
        private Boolean readonly = Boolean.FALSE;
        private Boolean disabled = Boolean.FALSE;
        private Boolean hidden = Boolean.FALSE;
        private Boolean showChineseUpper = Boolean.FALSE;
        private Integer precision;
        private BigDecimal min;
        private BigDecimal max;
        private Integer minLength;
        private Integer maxLength;
        private String regexPreset;
        private String customRegex;
        private String defaultMaskRule = "NONE";
        private String visibleExpr;
        private String disabledExpr;
        private String formulaExpr;

        // ===== 数据源与父子级联 =====
        private DataSourceConfig dataSource;
        private String parentFieldId;
        private List<OptionItem> options = new ArrayList<>();
        private List<DataLinkageItem> dataLinkage = new ArrayList<>();

        // ===== 自动流水号 serial-no =====
        private SerialRule serialRule;

        // ===== 关联审批单 linked-process =====
        private List<String> targetProcessKeys = new ArrayList<>();
        private List<String> allowedStatuses = new ArrayList<>(List.of("PASSED", "AUTO_PASSED"));
        private Boolean exclusiveLock = Boolean.FALSE;

        // ===== 工作日历时长 date-range-duration =====
        private String granularity = "HALF_DAY";
        private Boolean useHolidayCalendar = Boolean.TRUE;

        // ===== 手写签名 signature =====
        private Boolean allowReuseLast = Boolean.TRUE;

        // ===== 文件/图片上传 =====
        private Integer maxSizeMb = 10;
        private Integer maxCount = 5;
        private List<String> acceptExts = new ArrayList<>();

        // ===== 布局容器 section / tabs / collapse =====
        private Boolean collapsible = Boolean.FALSE;
        private List<TabPaneDef> panes = new ArrayList<>();
        private List<FormItemDef> children = new ArrayList<>();

        // ===== 明细子表 sub-table =====
        private Boolean allowAdd = Boolean.TRUE;
        private Boolean allowDelete = Boolean.TRUE;
        private Boolean allowCopyRow = Boolean.TRUE;
        private Boolean allowSort = Boolean.TRUE;
        private Boolean allowExcelImport = Boolean.TRUE;
        private Boolean allowClipboardPaste = Boolean.TRUE;
        private Integer maxRows = 200;
        private List<SubTableColumn> columns = new ArrayList<>();
        private List<SummaryColumn> summaryColumns = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TabPaneDef implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String title;
        private List<FormItemDef> children = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OptionItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String label;
        private String value;
        private String parentValue;
        private List<OptionItem> children = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DataSourceConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private String mode = "STATIC";
        private String dictType;
        private String entityType;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DataLinkageItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String sourceProp;
        private String targetFieldId;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SerialRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private String prefix = "WF-";
        private String datePattern = "YYYYMMDD";
        private Integer digits = 4;
        private String resetCycle = "DAILY";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SubTableColumn implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String type = "text";
        private String label;
        private Boolean required = Boolean.FALSE;
        private Integer width = 160;
        private Integer precision;
        private BigDecimal min;
        private BigDecimal max;
        private DataSourceConfig dataSource;
        private List<OptionItem> options = new ArrayList<>();
        private String formulaExpr;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SummaryColumn implements Serializable {
        private static final long serialVersionUID = 1L;
        private String columnId;
        private String aggregation = "SUM";
        private String label;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CrossFieldValidation implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String expr;
        private String message;
        private List<String> targetFieldIds = new ArrayList<>();
    }
}
