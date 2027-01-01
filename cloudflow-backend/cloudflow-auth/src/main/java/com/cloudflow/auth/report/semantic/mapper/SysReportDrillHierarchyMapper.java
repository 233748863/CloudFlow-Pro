package com.cloudflow.auth.report.semantic.mapper;

import com.cloudflow.auth.report.semantic.entity.SysReportDrillHierarchy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * BI 维度下钻层级路径 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysReportDrillHierarchyMapper {

    List<SysReportDrillHierarchy> selectByDatasetCode(
            @Param("tenantId") Long tenantId,
            @Param("datasetCode") String datasetCode);

    SysReportDrillHierarchy selectById(
            @Param("tenantId") Long tenantId,
            @Param("hierarchyId") Long hierarchyId);

    int insertHierarchy(SysReportDrillHierarchy hierarchy);

    int updateHierarchy(SysReportDrillHierarchy hierarchy);

    int softDelete(
            @Param("tenantId") Long tenantId,
            @Param("hierarchyId") Long hierarchyId,
            @Param("updateBy") String updateBy);
}
