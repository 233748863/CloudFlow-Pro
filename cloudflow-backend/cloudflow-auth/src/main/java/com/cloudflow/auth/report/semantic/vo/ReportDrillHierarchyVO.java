package com.cloudflow.auth.report.semantic.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * BI 维度下钻层级路径展示视图。
 */
@Data
public class ReportDrillHierarchyVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long hierarchyId;
    private String datasetCode;
    private String hierarchyName;
    private List<String> levelColumns;
    private String status;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
