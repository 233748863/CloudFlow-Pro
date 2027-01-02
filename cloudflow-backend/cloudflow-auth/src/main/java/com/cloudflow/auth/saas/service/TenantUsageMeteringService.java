package com.cloudflow.auth.saas.service;

import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysTenantPackage;
import com.cloudflow.auth.mapper.SysTenantMapper;
import com.cloudflow.auth.saas.domain.SysQuotaAlertLog;
import com.cloudflow.auth.saas.domain.SysUsageMetricDaily;
import com.cloudflow.auth.saas.mapper.SysUsageMeteringMapper;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.redis.metering.TenantUsageRecorder;
import com.cloudflow.common.tenant.TenantBroker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 租户 6 维资源用量计量与超额预警服务：
 * ACTIVE_USERS、STORAGE_MB、OPEN_API_CALLS、AUTOMATION_RUNS、WEBHOOK_DELIVERIES、ESIGN_ENVELOPES。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantUsageMeteringService {

    public static final String POLICY_WARN_ONLY = "WARN_ONLY";
    public static final String POLICY_THROTTLE = "THROTTLE";
    public static final String POLICY_HARD_BLOCK = "HARD_BLOCK";

    private static final List<String> ALL_METRICS = List.of(
            TenantUsageRecorder.METRIC_ACTIVE_USERS,
            TenantUsageRecorder.METRIC_STORAGE_MB,
            TenantUsageRecorder.METRIC_OPEN_API_CALLS,
            TenantUsageRecorder.METRIC_AUTOMATION_RUNS,
            TenantUsageRecorder.METRIC_WEBHOOK_DELIVERIES,
            TenantUsageRecorder.METRIC_ESIGN_ENVELOPES
    );

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final SysUsageMeteringMapper meteringMapper;
    private final SysTenantMapper tenantMapper;
    private final TenantUsageRecorder usageRecorder;
    private final ObjectMapper objectMapper;

    public record QuotaRule(long limit, String overagePolicy) implements Serializable {
    }

    public record MetricCardVO(
            String metricCode,
            String metricName,
            String unit,
            long usageValue,
            long quotaLimit,
            double utilizationPct,
            String overagePolicy,
            String alertState) implements Serializable {
    }

    public record DailyPointVO(
            String statDate,
            Map<String, Long> values) implements Serializable {
    }

    public record QuotaAlertVO(
            Long alertId,
            Long tenantId,
            String periodMonth,
            String metricCode,
            Integer thresholdLevel,
            Long usageValue,
            Long quotaLimit,
            String actionTaken,
            LocalDateTime notifiedTime) implements Serializable {
    }

    public record TenantUsageOverviewVO(
            Long tenantId,
            String tenantName,
            String periodMonth,
            List<MetricCardVO> metrics,
            List<DailyPointVO> dailyTrend,
            List<QuotaAlertVO> recentAlerts) implements Serializable {
    }

    public record QuotaDecision(
            boolean allowed,
            String policy,
            int thresholdLevel,
            long currentUsage,
            long quotaLimit) implements Serializable {
    }

    /**
     * 聚合指定租户当日 6 维用量并评估当月配额告警（80%/95%/100%）。
     */
    public int aggregateForTenant(Long tenantId, LocalDate statDate) {
        if (tenantId == null || tenantId <= 0) {
            return 0;
        }
        LocalDate targetDate = statDate == null ? LocalDate.now() : statDate;
        LocalDateTime now = LocalDateTime.now();
        return TenantBroker.applyWithoutTenant(ignored -> {
            SysTenant tenant = tenantMapper.selectById(tenantId);
            if (tenant == null || Integer.valueOf(1).equals(tenant.getDeleted())) {
                return 0;
            }
            SysTenantPackage pkg = tenant.getPackageId() == null
                    ? null
                    : meteringMapper.selectPackageById(tenant.getPackageId());
            Map<String, QuotaRule> quotas = resolveQuotaRules(tenant, pkg);
            Map<String, Long> redisDaily = usageRecorder.readDailyAll(tenantId, targetDate);

            long activeUsers = meteringMapper.countActiveUsersByTenant(tenantId);
            long storageMb = tenant.getStorageUsed() == null ? 0L : tenant.getStorageUsed();
            long autoRuns = Math.max(safeCount(() -> meteringMapper.countAutoRunsOnDate(tenantId, targetDate)),
                    redisDaily.getOrDefault(TenantUsageRecorder.METRIC_AUTOMATION_RUNS, 0L));
            long webhookDeliveries = Math.max(safeCount(() -> meteringMapper.countWebhookDeliveriesOnDate(tenantId, targetDate)),
                    redisDaily.getOrDefault(TenantUsageRecorder.METRIC_WEBHOOK_DELIVERIES, 0L));
            long openApiCalls = Math.max(safeCount(() -> meteringMapper.sumOAuthCallsOnDate(tenantId, targetDate)),
                    redisDaily.getOrDefault(TenantUsageRecorder.METRIC_OPEN_API_CALLS, 0L));
            long esignEnvelopes = redisDaily.getOrDefault(TenantUsageRecorder.METRIC_ESIGN_ENVELOPES, 0L);

            Map<String, Long> todayMap = new LinkedHashMap<>();
            todayMap.put(TenantUsageRecorder.METRIC_ACTIVE_USERS, activeUsers);
            todayMap.put(TenantUsageRecorder.METRIC_STORAGE_MB, storageMb);
            todayMap.put(TenantUsageRecorder.METRIC_OPEN_API_CALLS, openApiCalls);
            todayMap.put(TenantUsageRecorder.METRIC_AUTOMATION_RUNS, autoRuns);
            todayMap.put(TenantUsageRecorder.METRIC_WEBHOOK_DELIVERIES, webhookDeliveries);
            todayMap.put(TenantUsageRecorder.METRIC_ESIGN_ENVELOPES, esignEnvelopes);

            for (Map.Entry<String, Long> entry : todayMap.entrySet()) {
                QuotaRule qr = quotas.getOrDefault(entry.getKey(), new QuotaRule(0L, POLICY_WARN_ONLY));
                meteringMapper.upsertDailyMetric(tenantId, targetDate, entry.getKey(), entry.getValue(), qr.limit(), now);
            }

            YearMonth ym = YearMonth.from(targetDate);
            String periodMonth = MONTH_FMT.format(ym);
            List<SysUsageMeteringMapper.MonthlyUsageRow> monthly = meteringMapper.selectMonthlySums(
                    tenantId, ym.atDay(1), ym.atEndOfMonth());
            Map<String, SysUsageMeteringMapper.MonthlyUsageRow> monthlyMap = new LinkedHashMap<>();
            if (monthly != null) {
                for (SysUsageMeteringMapper.MonthlyUsageRow row : monthly) {
                    monthlyMap.put(row.metricCode(), row);
                }
            }
            int alertsTriggered = 0;
            for (String code : ALL_METRICS) {
                QuotaRule qr = quotas.getOrDefault(code, new QuotaRule(0L, POLICY_WARN_ONLY));
                if (qr.limit() <= 0L) {
                    continue;
                }
                long effectiveUsage = resolveEffectiveMonthlyUsage(code, todayMap.getOrDefault(code, 0L), monthlyMap.get(code));
                int threshold = detectThreshold(effectiveUsage, qr.limit());
                if (threshold >= 80) {
                    alertsTriggered += recordThresholdAlerts(tenantId, periodMonth, code, threshold, effectiveUsage, qr, now);
                }
            }
            return alertsTriggered;
        });
    }

    public int aggregateAllActiveTenants(LocalDate statDate) {
        LocalDate target = statDate == null ? LocalDate.now() : statDate;
        List<Long> tenantIds = TenantBroker.applyWithoutTenant(ignored -> meteringMapper.selectAllActiveTenantIds());
        int totalTenants = 0;
        if (tenantIds != null) {
            for (Long tid : tenantIds) {
                try {
                    aggregateForTenant(tid, target);
                    totalTenants++;
                } catch (Exception e) {
                    log.warn("聚合租户六维资源用量失败: tenantId={}, err={}", tid, e.getMessage());
                }
            }
        }
        return totalTenants;
    }

    public TenantUsageOverviewVO getOverview(Long tenantId, int days) {
        if (tenantId == null || tenantId <= 0) {
            throw new ServiceException("租户标识无效", 400);
        }
        int windowDays = Math.max(7, Math.min(31, days <= 0 ? 14 : days));
        LocalDate today = LocalDate.now();
        aggregateForTenant(tenantId, today);

        return TenantBroker.applyWithoutTenant(ignored -> {
            SysTenant tenant = tenantMapper.selectById(tenantId);
            if (tenant == null) {
                throw new ServiceException("租户不存在: " + tenantId, 404);
            }
            SysTenantPackage pkg = tenant.getPackageId() == null
                    ? null : meteringMapper.selectPackageById(tenant.getPackageId());
            Map<String, QuotaRule> quotas = resolveQuotaRules(tenant, pkg);

            YearMonth ym = YearMonth.from(today);
            String periodMonth = MONTH_FMT.format(ym);
            List<SysUsageMeteringMapper.MonthlyUsageRow> monthly = meteringMapper.selectMonthlySums(
                    tenantId, ym.atDay(1), ym.atEndOfMonth());
            Map<String, SysUsageMeteringMapper.MonthlyUsageRow> monthlyMap = new LinkedHashMap<>();
            if (monthly != null) {
                for (SysUsageMeteringMapper.MonthlyUsageRow row : monthly) {
                    monthlyMap.put(row.metricCode(), row);
                }
            }

            List<SysUsageMetricDaily> range = meteringMapper.selectDailyRange(
                    tenantId, today.minusDays(windowDays - 1L), today);
            Map<String, Map<String, Long>> byDate = new LinkedHashMap<>();
            for (int i = windowDays - 1; i >= 0; i--) {
                String d = today.minusDays(i).toString();
                Map<String, Long> empty = new LinkedHashMap<>();
                for (String code : ALL_METRICS) {
                    empty.put(code, 0L);
                }
                byDate.put(d, empty);
            }
            if (range != null) {
                for (SysUsageMetricDaily item : range) {
                    String d = item.getStatDate().toString();
                    byDate.computeIfAbsent(d, k -> new LinkedHashMap<>())
                            .put(item.getMetricCode(), item.getUsageValue() == null ? 0L : item.getUsageValue());
                }
            }
            List<DailyPointVO> trend = new ArrayList<>();
            for (Map.Entry<String, Map<String, Long>> entry : byDate.entrySet()) {
                trend.add(new DailyPointVO(entry.getKey(), entry.getValue()));
            }

            Map<String, Long> todayVals = byDate.getOrDefault(today.toString(), Map.of());
            List<MetricCardVO> cards = new ArrayList<>();
            for (String code : ALL_METRICS) {
                QuotaRule qr = quotas.getOrDefault(code, new QuotaRule(0L, POLICY_WARN_ONLY));
                long usage = resolveEffectiveMonthlyUsage(code, todayVals.getOrDefault(code, 0L), monthlyMap.get(code));
                double pct = qr.limit() <= 0L
                        ? 0.0
                        : BigDecimal.valueOf(usage)
                                .multiply(BigDecimal.valueOf(100))
                                .divide(BigDecimal.valueOf(qr.limit()), 1, RoundingMode.HALF_UP)
                                .doubleValue();
                String state = pct >= 100.0 ? "EXCEEDED" : (pct >= 95.0 ? "CRITICAL" : (pct >= 80.0 ? "WARNING" : "NORMAL"));
                cards.add(new MetricCardVO(code, metricLabel(code), metricUnit(code), usage, qr.limit(), pct, qr.overagePolicy(), state));
            }

            List<SysQuotaAlertLog> alerts = meteringMapper.selectRecentAlerts(tenantId, periodMonth, 20);
            List<QuotaAlertVO> alertVOs = alerts == null ? List.of() : alerts.stream()
                    .map(a -> new QuotaAlertVO(
                            a.getAlertId(), a.getTenantId(), a.getPeriodMonth(), a.getMetricCode(),
                            a.getThresholdLevel(), a.getUsageValue(), a.getQuotaLimit(),
                            a.getActionTaken(), a.getNotifiedTime()))
                    .toList();
            return new TenantUsageOverviewVO(tenantId, tenant.getTenantName(), periodMonth, cards, trend, alertVOs);
        });
    }

    public List<QuotaAlertVO> listAlerts(Long tenantId, String periodMonth) {
        if (tenantId == null || tenantId <= 0) {
            throw new ServiceException("租户标识无效", 400);
        }
        return TenantBroker.applyWithoutTenant(ignored -> {
            List<SysQuotaAlertLog> rows = meteringMapper.selectRecentAlerts(tenantId, periodMonth, 50);
            return rows == null ? List.of() : rows.stream()
                    .map(a -> new QuotaAlertVO(
                            a.getAlertId(), a.getTenantId(), a.getPeriodMonth(), a.getMetricCode(),
                            a.getThresholdLevel(), a.getUsageValue(), a.getQuotaLimit(),
                            a.getActionTaken(), a.getNotifiedTime()))
                    .toList();
        });
    }

    public static QuotaDecision evaluateQuotaDecision(long usage, QuotaRule rule) {
        if (rule == null || rule.limit() <= 0L) {
            return new QuotaDecision(true, POLICY_WARN_ONLY, 0, usage, 0L);
        }
        int threshold = detectThreshold(usage, rule.limit());
        String policy = StringUtils.hasText(rule.overagePolicy()) ? rule.overagePolicy() : POLICY_WARN_ONLY;
        boolean allowed = threshold < 100 || !POLICY_HARD_BLOCK.equalsIgnoreCase(policy);
        return new QuotaDecision(allowed, policy, threshold, usage, rule.limit());
    }

    public static int detectThreshold(long usage, long limit) {
        if (limit <= 0L || usage <= 0L) {
            return 0;
        }
        long pct = (usage * 100L) / limit;
        if (pct >= 100L) {
            return 100;
        }
        if (pct >= 95L) {
            return 95;
        }
        if (pct >= 80L) {
            return 80;
        }
        return 0;
    }

    public Map<String, QuotaRule> resolveQuotaRules(SysTenant tenant, SysTenantPackage pkg) {
        Map<String, QuotaRule> rules = new LinkedHashMap<>();
        long userLimit = tenant != null && tenant.getUserLimit() != null && tenant.getUserLimit() > 0
                ? tenant.getUserLimit() : (pkg != null && pkg.getMaxUsers() != null ? pkg.getMaxUsers() : 100L);
        long storageLimit = tenant != null && tenant.getStorageLimit() != null && tenant.getStorageLimit() > 0
                ? tenant.getStorageLimit() : (pkg != null && pkg.getMaxStorageMb() != null ? pkg.getMaxStorageMb() : 10240L);

        rules.put(TenantUsageRecorder.METRIC_ACTIVE_USERS, new QuotaRule(userLimit, POLICY_HARD_BLOCK));
        rules.put(TenantUsageRecorder.METRIC_STORAGE_MB, new QuotaRule(storageLimit, POLICY_HARD_BLOCK));
        rules.put(TenantUsageRecorder.METRIC_OPEN_API_CALLS, new QuotaRule(100_000L, POLICY_THROTTLE));
        rules.put(TenantUsageRecorder.METRIC_AUTOMATION_RUNS, new QuotaRule(10_000L, POLICY_WARN_ONLY));
        rules.put(TenantUsageRecorder.METRIC_WEBHOOK_DELIVERIES, new QuotaRule(50_000L, POLICY_WARN_ONLY));
        rules.put(TenantUsageRecorder.METRIC_ESIGN_ENVELOPES, new QuotaRule(500L, POLICY_WARN_ONLY));

        if (pkg != null && StringUtils.hasText(pkg.getQuotaConfigJson())) {
            try {
                JsonNode root = objectMapper.readTree(pkg.getQuotaConfigJson());
                if (root != null && root.isObject()) {
                    for (String code : ALL_METRICS) {
                        JsonNode node = root.get(code);
                        if (node != null && node.isObject()) {
                            long lim = node.path("limit").asLong(rules.get(code).limit());
                            String pol = node.path("policy").asText(rules.get(code).overagePolicy());
                            rules.put(code, new QuotaRule(Math.max(0L, lim), pol));
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("解析套餐六维配额配置失败，使用默认配额: packageId={}, err={}", pkg.getPackageId(), e.getMessage());
            }
        }
        return rules;
    }

    private long resolveEffectiveMonthlyUsage(
            String metricCode,
            long todayValue,
            SysUsageMeteringMapper.MonthlyUsageRow row) {
        if (TenantUsageRecorder.METRIC_ACTIVE_USERS.equals(metricCode)
                || TenantUsageRecorder.METRIC_STORAGE_MB.equals(metricCode)) {
            return todayValue;
        }
        long sum = row == null || row.totalUsage() == null ? 0L : row.totalUsage();
        return Math.max(sum, todayValue);
    }

    private int recordThresholdAlerts(
            Long tenantId,
            String periodMonth,
            String metricCode,
            int reachedLevel,
            long usageValue,
            QuotaRule rule,
            LocalDateTime now) {
        int inserted = 0;
        for (int level : new int[]{80, 95, 100}) {
            if (reachedLevel >= level) {
                int rows = meteringMapper.insertQuotaAlertIgnore(
                        tenantId, periodMonth, metricCode, level, usageValue, rule.limit(), rule.overagePolicy(), now);
                if (rows > 0) {
                    inserted++;
                    log.warn("租户资源配额预警触发: tenantId={}, month={}, metric={}, level={}%, usage={}/{}, policy={}",
                            tenantId, periodMonth, metricCode, level, usageValue, rule.limit(), rule.overagePolicy());
                }
            }
        }
        return inserted;
    }

    private long safeCount(java.util.function.LongSupplier supplier) {
        try {
            return supplier.getAsLong();
        } catch (Exception e) {
            return 0L;
        }
    }

    private String metricLabel(String code) {
        return switch (code) {
            case TenantUsageRecorder.METRIC_ACTIVE_USERS -> "活跃用户数";
            case TenantUsageRecorder.METRIC_STORAGE_MB -> "文件存储占用";
            case TenantUsageRecorder.METRIC_OPEN_API_CALLS -> "开放平台调用";
            case TenantUsageRecorder.METRIC_AUTOMATION_RUNS -> "自动化规则运行";
            case TenantUsageRecorder.METRIC_WEBHOOK_DELIVERIES -> "Webhook 出站投递";
            case TenantUsageRecorder.METRIC_ESIGN_ENVELOPES -> "电子签章存证份数";
            default -> code;
        };
    }

    private String metricUnit(String code) {
        return switch (code) {
            case TenantUsageRecorder.METRIC_ACTIVE_USERS -> "人";
            case TenantUsageRecorder.METRIC_STORAGE_MB -> "MB";
            case TenantUsageRecorder.METRIC_ESIGN_ENVELOPES -> "份";
            default -> "次";
        };
    }
}
