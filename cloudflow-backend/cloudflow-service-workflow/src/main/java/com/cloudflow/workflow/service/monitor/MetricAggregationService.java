package com.cloudflow.workflow.service.monitor;

import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfMetricHourly;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfMetricHourlyMapper;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 真实小时级效能与 P50/P95 分位耗时聚合计算器（彻底取代前端公式伪造延迟曲线）。
 */
@Service
@RequiredArgsConstructor
public class MetricAggregationService {

    private final WfInstanceMapper instanceMapper;
    private final WfMetricHourlyMapper metricHourlyMapper;
    private final BusinessTypeRegistry businessTypeRegistry;

    public int aggregateWindow(Long tenantId, LocalDateTime fromHour, LocalDateTime toHour) {
        LocalDateTime bucket = fromHour.truncatedTo(ChronoUnit.HOURS);
        int written = 0;
        while (!bucket.isAfter(toHour)) {
            LocalDateTime nextBucket = bucket.plusHours(1);
            List<WfInstance> instances = instanceMapper.selectFinishedInRange(tenantId, bucket, nextBucket);
            if (!instances.isEmpty()) {
                Map<String, List<WfInstance>> grouped = new LinkedHashMap<>();
                grouped.put("__ALL__", instances);
                for (WfInstance inst : instances) {
                    grouped.computeIfAbsent(inst.getProcessKey(), k -> new ArrayList<>()).add(inst);
                }
                for (Map.Entry<String, List<WfInstance>> entry : grouped.entrySet()) {
                    WfMetricHourly metric = computeHourlyMetric(tenantId, bucket, entry.getKey(), entry.getValue(), bucket, nextBucket);
                    metricHourlyMapper.upsertHourly(metric);
                    written++;
                }
            }
            bucket = nextBucket;
        }
        return written;
    }

    public static long percentile(List<Long> sortedValues, double pct) {
        if (sortedValues == null || sortedValues.isEmpty()) {
            return 0L;
        }
        int idx = (int) Math.ceil((pct / 100.0) * sortedValues.size()) - 1;
        idx = Math.max(0, Math.min(sortedValues.size() - 1, idx));
        return sortedValues.get(idx);
    }

    private WfMetricHourly computeHourlyMetric(Long tenantId, LocalDateTime bucketHour, String processKey,
                                               List<WfInstance> list, LocalDateTime start, LocalDateTime end) {
        int started = 0;
        int completed = 0;
        int rejected = 0;
        int withdrawn = 0;
        List<Long> durations = new ArrayList<>();
        String module = "WORKFLOW";

        for (WfInstance inst : list) {
            if (inst.getStartTime() != null && !inst.getStartTime().isBefore(start) && inst.getStartTime().isBefore(end)) {
                started++;
            }
            if (inst.getEndTime() != null && !inst.getEndTime().isBefore(start) && inst.getEndTime().isBefore(end)) {
                String st = inst.getStatus();
                if ("PASSED".equals(st) || "AUTO_PASSED".equals(st)) {
                    completed++;
                } else if ("REJECTED".equals(st)) {
                    rejected++;
                } else if ("WITHDRAWN".equals(st) || "TERMINATED".equals(st) || "INVALIDATED".equals(st)) {
                    withdrawn++;
                }
                if (inst.getDurationMs() != null && inst.getDurationMs() > 0L) {
                    durations.add(inst.getDurationMs());
                }
            }
            if (!"__ALL__".equals(processKey) && inst.getBusinessType() != null) {
                BusinessTypeDef def = businessTypeRegistry.find(inst.getBusinessType()).orElse(null);
                if (def != null && def.getModule() != null) {
                    module = def.getModule().toUpperCase(Locale.ROOT);
                }
            }
        }

        Collections.sort(durations);
        long sum = 0L;
        for (Long d : durations) {
            sum += d;
        }
        long avg = durations.isEmpty() ? 0L : (sum / durations.size());
        long p50 = percentile(durations, 50.0);
        long p95 = percentile(durations, 95.0);
        long max = durations.isEmpty() ? 0L : durations.get(durations.size() - 1);

        WfMetricHourly m = new WfMetricHourly();
        m.setTenantId(tenantId);
        m.setBucketHour(bucketHour);
        m.setProcessKey(processKey);
        m.setBusinessModule(module);
        m.setStartedCount(started);
        m.setCompletedCount(completed);
        m.setRejectedCount(rejected);
        m.setWithdrawnCount(withdrawn);
        m.setTimeoutCount(0);
        m.setAnomalyCount(0);
        m.setAvgDurationMs(avg);
        m.setP50DurationMs(p50);
        m.setP95DurationMs(p95);
        m.setMaxDurationMs(max);
        return m;
    }
}
