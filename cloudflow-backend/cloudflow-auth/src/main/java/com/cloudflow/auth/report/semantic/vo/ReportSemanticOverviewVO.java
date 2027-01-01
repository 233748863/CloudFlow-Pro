package com.cloudflow.auth.report.semantic.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * BI 单个白名单数据集的语义治理总览聚合视图。
 */
@Data
public class ReportSemanticOverviewVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long datasetId;
    private String datasetCode;
    private String datasetName;
    private String module;
    private String description;
    private List<String> allowedFunctions;
    private List<ReportSemanticFieldVO> fields;
    private List<ReportMetricVO> metrics;
    private List<ReportDrillHierarchyVO> hierarchies;
}
