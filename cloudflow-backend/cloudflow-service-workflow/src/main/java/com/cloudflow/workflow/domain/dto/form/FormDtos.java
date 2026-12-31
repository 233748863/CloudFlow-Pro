package com.cloudflow.workflow.domain.dto.form;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

public final class FormDtos {

    private FormDtos() {
    }

    @Data
    public static class FormQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long categoryId;
        private String status;
        private String keyword;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    @Data
    public static class FormSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String formKey;
        private String formName;
        private Long categoryId;
        private String description;
        private String status = "PUBLISHED";
        private FormSchemaDsl schema;
        private String changeLog;
    }

    @Data
    public static class FormCloneReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String formKey;
        private String formName;
        private Long categoryId;
    }

    @Data
    public static class FormRollbackReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Integer targetVersionNo;
        private String changeLog;
    }

    @Data
    public static class CalcDurationReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private String startTime;
        private String endTime;
        /** HALF_DAY / FULL_DAY / HOUR */
        private String granularity = "HALF_DAY";
        private Boolean useHolidayCalendar = Boolean.TRUE;
    }

    @Data
    public static class LinkageResolveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        /** USER / DEPT / LINKED_PROCESS / HR_EMPLOYEE / DICT */
        private String sourceType;
        private String sourceValue;
        private List<String> requestedProps;
    }

    @Data
    public static class FormRecordQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        private String keyword;
        private String status;
        private String startDateFrom;
        private String startDateTo;
        private Map<String, String> fieldFilters;
        private List<String> exportFieldIds;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }
}
