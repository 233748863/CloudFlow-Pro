package com.cloudflow.auth.automation.mapper;

import com.cloudflow.auth.automation.entity.SysAutoRun;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 无代码自动化运行轨迹主表 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysAutoRunMapper {

    int insertRun(SysAutoRun run);

    int updateRunResult(SysAutoRun run);

    SysAutoRun selectById(
            @Param("tenantId") Long tenantId,
            @Param("runId") Long runId);

    List<SysAutoRun> selectPage(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId,
            @Param("status") String status,
            @Param("traceId") String traceId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    long countPage(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId,
            @Param("status") String status,
            @Param("traceId") String traceId);

    long countRuleRunsSince(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId,
            @Param("sinceTime") LocalDateTime sinceTime);

    List<SysAutoRun> selectWaitingToResume(
            @Param("now") LocalDateTime now,
            @Param("limit") int limit);

    int claimWaitingRun(
            @Param("tenantId") Long tenantId,
            @Param("runId") Long runId,
            @Param("updateBy") String updateBy);
}
