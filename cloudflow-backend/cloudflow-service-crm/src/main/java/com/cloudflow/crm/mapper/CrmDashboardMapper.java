package com.cloudflow.crm.mapper;

import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.vo.CrmDashboardOverviewVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 驾驶舱单 SQL 聚合 Mapper（100% SQL 在 XML 中实现，零 N+1 循环）。
 */
@Mapper
public interface CrmDashboardMapper {

    CrmDashboardOverviewVO.KpiMetricsVO selectOverviewMetrics(
            @Param("tenantId") Long tenantId,
            @Param("monthStart") LocalDateTime monthStart,
            @Param("today") LocalDate today,
            @Param("renewalEnd") LocalDate renewalEnd,
            @Param("now") LocalDateTime now,
            @Param("dataScope") DataScope dataScope);

    List<CrmDashboardOverviewVO.StageSummaryVO> selectOpportunityFunnel(
            @Param("tenantId") Long tenantId,
            @Param("dataScope") DataScope dataScope);
}
