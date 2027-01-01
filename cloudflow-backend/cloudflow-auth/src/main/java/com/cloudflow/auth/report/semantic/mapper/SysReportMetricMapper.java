package com.cloudflow.auth.report.semantic.mapper;

import com.cloudflow.auth.report.semantic.entity.SysReportMetric;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * BI 受控计算指标 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysReportMetricMapper {

    List<SysReportMetric> selectByDatasetCode(
            @Param("tenantId") Long tenantId,
            @Param("datasetCode") String datasetCode);

    SysReportMetric selectById(
            @Param("tenantId") Long tenantId,
            @Param("metricId") Long metricId);

    SysReportMetric selectByCode(
            @Param("tenantId") Long tenantId,
            @Param("datasetCode") String datasetCode,
            @Param("metricCode") String metricCode);

    int insertMetric(SysReportMetric metric);

    int updateMetric(SysReportMetric metric);

    int softDelete(
            @Param("tenantId") Long tenantId,
            @Param("metricId") Long metricId,
            @Param("updateBy") String updateBy);
}
