package com.cloudflow.auth.automation.mapper;

import com.cloudflow.auth.automation.entity.SysAutoRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 无代码自动化规则 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysAutoRuleMapper {

    List<SysAutoRule> selectByTenant(
            @Param("tenantId") Long tenantId,
            @Param("keyword") String keyword,
            @Param("triggerType") String triggerType,
            @Param("status") String status);

    SysAutoRule selectById(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId);

    SysAutoRule selectByCode(
            @Param("tenantId") Long tenantId,
            @Param("ruleCode") String ruleCode);

    SysAutoRule selectActiveInboundByCode(@Param("ruleCode") String ruleCode);

    List<SysAutoRule> selectActiveByDomainEvent(
            @Param("tenantId") Long tenantId,
            @Param("triggerEventType") String triggerEventType);

    List<SysAutoRule> selectActiveScheduledRules();

    int insertRule(SysAutoRule rule);

    int updateRule(SysAutoRule rule);

    int updateStatus(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId,
            @Param("status") String status,
            @Param("version") Integer version,
            @Param("updateBy") String updateBy);

    int incrementRunStats(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId,
            @Param("failedIncrement") int failedIncrement,
            @Param("lastRunTime") LocalDateTime lastRunTime);

    int softDelete(
            @Param("tenantId") Long tenantId,
            @Param("ruleId") Long ruleId,
            @Param("updateBy") String updateBy);
}
