package com.cloudflow.auth.automation.mapper;

import com.cloudflow.auth.automation.entity.SysAutoRunStep;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 无代码自动化步骤明细 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysAutoRunStepMapper {

    int insertStep(SysAutoRunStep step);

    List<SysAutoRunStep> selectByRunId(
            @Param("tenantId") Long tenantId,
            @Param("runId") Long runId);
}
