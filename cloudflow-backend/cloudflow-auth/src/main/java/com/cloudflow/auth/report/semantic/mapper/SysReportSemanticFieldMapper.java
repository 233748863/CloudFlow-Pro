package com.cloudflow.auth.report.semantic.mapper;

import com.cloudflow.auth.report.semantic.entity.SysReportSemanticField;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * BI 语义层字段元数据 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysReportSemanticFieldMapper {

    List<SysReportSemanticField> selectByDatasetCode(
            @Param("tenantId") Long tenantId,
            @Param("datasetCode") String datasetCode);

    int upsertSemanticField(SysReportSemanticField field);
}
