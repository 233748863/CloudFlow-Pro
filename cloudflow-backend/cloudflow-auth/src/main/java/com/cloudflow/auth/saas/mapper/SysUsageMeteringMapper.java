package com.cloudflow.auth.saas.mapper;

import com.cloudflow.auth.saas.domain.SysQuotaAlertLog;
import com.cloudflow.auth.saas.domain.SysUsageMetricDaily;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysUsageMeteringMapper {

    int upsertDailyMetric(
            @Param("tenantId") Long tenantId,
            @Param("statDate") LocalDate statDate,
            @Param("metricCode") String metricCode,
            @Param("usageValue") long usageValue,
            @Param("quotaLimit") long quotaLimit,
            @Param("now") LocalDateTime now);

    List<SysUsageMetricDaily> selectDailyRange(
            @Param("tenantId") Long tenantId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    List<MonthlyUsageRow> selectMonthlySums(
            @Param("tenantId") Long tenantId,
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd);

    int insertQuotaAlertIgnore(
            @Param("tenantId") Long tenantId,
            @Param("periodMonth") String periodMonth,
            @Param("metricCode") String metricCode,
            @Param("thresholdLevel") int thresholdLevel,
            @Param("usageValue") long usageValue,
            @Param("quotaLimit") long quotaLimit,
            @Param("actionTaken") String actionTaken,
            @Param("now") LocalDateTime now);

    List<SysQuotaAlertLog> selectRecentAlerts(
            @Param("tenantId") Long tenantId,
            @Param("periodMonth") String periodMonth,
            @Param("limit") int limit);

    long countActiveUsersByTenant(@Param("tenantId") Long tenantId);

    long countAutoRunsOnDate(@Param("tenantId") Long tenantId, @Param("statDate") LocalDate statDate);

    long countWebhookDeliveriesOnDate(@Param("tenantId") Long tenantId, @Param("statDate") LocalDate statDate);

    long sumOAuthCallsOnDate(@Param("tenantId") Long tenantId, @Param("statDate") LocalDate statDate);

    List<Long> selectAllActiveTenantIds();

    com.cloudflow.auth.domain.SysTenantPackage selectPackageById(@Param("packageId") Long packageId);

    int upsertOAuthClientDailyUsage(
            @Param("tenantId") Long tenantId,
            @Param("clientId") Long clientId,
            @Param("statDate") LocalDate statDate,
            @Param("scopeCode") String scopeCode,
            @Param("httpMethod") String httpMethod,
            @Param("callDelta") long callDelta,
            @Param("errorDelta") long errorDelta,
            @Param("now") LocalDateTime now);

    List<OAuthClientUsageRow> selectOAuthClientUsage(
            @Param("tenantId") Long tenantId,
            @Param("clientId") Long clientId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    record MonthlyUsageRow(String metricCode, Long totalUsage, Long maxUsage) {
    }

    record OAuthClientUsageRow(
            Long clientId,
            LocalDate statDate,
            String scopeCode,
            String httpMethod,
            Long callCount,
            Long errorCount) {
    }
}
