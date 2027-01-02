package com.cloudflow.workflow.service.analytics;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.mapper.WorkflowProcessMiningMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 流程挖掘（Process Mining）DFG 直接流转有向图与瓶颈耗时分析服务。
 */
@Service
@RequiredArgsConstructor
public class WorkflowProcessMiningService {

    private final WorkflowProcessMiningMapper miningMapper;

    public record DfgNodeVO(
            String nodeKey,
            String nodeName,
            int executionCount,
            double avgDurationMinutes,
            double p95DurationMinutes,
            int timeoutCount,
            int rejectCount,
            double rejectRatePct,
            double bottleneckScore) implements Serializable {
    }

    public record DfgEdgeVO(
            String sourceNodeKey,
            String targetNodeKey,
            int frequency,
            double avgTransitionMinutes,
            boolean reworkEdge) implements Serializable {
    }

    public record ProcessMiningDfgVO(
            String processKey,
            int windowDays,
            int totalInstances,
            int completedInstances,
            double avgCycleTimeMinutes,
            double reworkRatePct,
            String topBottleneckNodeName,
            List<DfgNodeVO> nodes,
            List<DfgEdgeVO> edges) implements Serializable {
    }

    public ProcessMiningDfgVO analyzeDfg(String processKey, int days) {
        Long tid = TenantContext.getTenantId();
        if (tid == null) {
            tid = UserContext.getTenantId();
        }
        if (tid == null) {
            tid = 100000L;
        }
        int windowDays = Math.max(1, Math.min(180, days <= 0 ? 30 : days));
        LocalDateTime since = LocalDateTime.now().minusDays(windowDays);
        List<WorkflowProcessMiningMapper.TaskTraceRow> tasks =
                miningMapper.selectTaskTraceForMining(tid, processKey, since, 5000);
        List<WorkflowProcessMiningMapper.InstanceCycleRow> instances =
                miningMapper.selectInstanceCyclesForMining(tid, processKey, since, 2000);
        return buildDfg(processKey, windowDays,
                tasks == null ? List.of() : tasks,
                instances == null ? List.of() : instances);
    }

    public static ProcessMiningDfgVO buildDfg(
            String processKey,
            int windowDays,
            List<WorkflowProcessMiningMapper.TaskTraceRow> tasks,
            List<WorkflowProcessMiningMapper.InstanceCycleRow> instances) {
        int totalInstances = instances.size();
        int completedCount = 0;
        long totalCycleMs = 0L;
        for (WorkflowProcessMiningMapper.InstanceCycleRow inst : instances) {
            if (inst.durationMs() != null && inst.durationMs() >= 0L) {
                completedCount++;
                totalCycleMs += inst.durationMs();
            }
        }
        double avgCycleMin = completedCount == 0 ? 0.0 : round1((totalCycleMs / (double) completedCount) / 60000.0);

        Map<String, List<WorkflowProcessMiningMapper.TaskTraceRow>> byInstance = new LinkedHashMap<>();
        Map<String, String> nodeNames = new HashMap<>();
        Map<String, List<Double>> nodeDurations = new HashMap<>();
        Map<String, Integer> nodeTimeouts = new HashMap<>();
        Map<String, Integer> nodeRejects = new HashMap<>();

        for (WorkflowProcessMiningMapper.TaskTraceRow row : tasks) {
            if (row == null || row.nodeKey() == null) {
                continue;
            }
            byInstance.computeIfAbsent(row.instanceId(), k -> new ArrayList<>()).add(row);
            nodeNames.putIfAbsent(row.nodeKey(), row.nodeName() == null ? row.nodeKey() : row.nodeName());
            double durMin = resolveTaskMinutes(row);
            nodeDurations.computeIfAbsent(row.nodeKey(), k -> new ArrayList<>()).add(durMin);
            if (Integer.valueOf(1).equals(row.isTimeout())) {
                nodeTimeouts.merge(row.nodeKey(), 1, Integer::sum);
            }
            if ("REJECTED".equalsIgnoreCase(row.status()) || "RETURNED".equalsIgnoreCase(row.status())) {
                nodeRejects.merge(row.nodeKey(), 1, Integer::sum);
            }
        }

        // 计算直接流转边（Directly-Follows Edges）与返工率
        Map<String, List<Double>> edgeTransitions = new LinkedHashMap<>();
        Map<String, Boolean> edgeRework = new HashMap<>();
        int reworkInstances = 0;
        for (List<WorkflowProcessMiningMapper.TaskTraceRow> trace : byInstance.values()) {
            Set<String> seenNodes = new HashSet<>();
            boolean instanceReworked = false;
            for (int i = 0; i < trace.size(); i++) {
                WorkflowProcessMiningMapper.TaskTraceRow curr = trace.get(i);
                if (!seenNodes.add(curr.nodeKey())) {
                    instanceReworked = true;
                }
                if (i > 0) {
                    WorkflowProcessMiningMapper.TaskTraceRow prev = trace.get(i - 1);
                    String edgeKey = prev.nodeKey() + "->" + curr.nodeKey();
                    double gapMin = 0.0;
                    if (prev.completeTime() != null && curr.createTime() != null) {
                        gapMin = Math.max(0.0, Duration.between(prev.completeTime(), curr.createTime()).toMillis() / 60000.0);
                    }
                    edgeTransitions.computeIfAbsent(edgeKey, k -> new ArrayList<>()).add(gapMin);
                    if (prev.nodeKey().equals(curr.nodeKey()) || seenNodes.contains(curr.nodeKey()) && instanceReworked) {
                        edgeRework.put(edgeKey, true);
                    }
                }
            }
            if (instanceReworked) {
                reworkInstances++;
            }
        }
        double reworkRate = byInstance.isEmpty() ? 0.0 : round1((reworkInstances * 100.0) / byInstance.size());

        List<DfgNodeVO> nodes = new ArrayList<>();
        for (Map.Entry<String, List<Double>> entry : nodeDurations.entrySet()) {
            String key = entry.getKey();
            List<Double> durs = entry.getValue();
            Collections.sort(durs);
            int count = durs.size();
            double sum = 0.0;
            for (Double d : durs) {
                sum += d;
            }
            double avg = count == 0 ? 0.0 : round1(sum / count);
            double p95 = count == 0 ? 0.0 : round1(durs.get(Math.min(count - 1, (int) Math.ceil(count * 0.95) - 1)));
            int timeouts = nodeTimeouts.getOrDefault(key, 0);
            int rejects = nodeRejects.getOrDefault(key, 0);
            double rejectRate = count == 0 ? 0.0 : round1((rejects * 100.0) / count);
            double bottleneckScore = round1(p95 * (1.0 + (timeouts * 0.5 / Math.max(1, count)) + (rejectRate / 100.0)));
            nodes.add(new DfgNodeVO(key, nodeNames.get(key), count, avg, p95, timeouts, rejects, rejectRate, bottleneckScore));
        }
        nodes.sort(Comparator.comparingDouble(DfgNodeVO::bottleneckScore).reversed());

        List<DfgEdgeVO> edges = new ArrayList<>();
        for (Map.Entry<String, List<Double>> entry : edgeTransitions.entrySet()) {
            String[] parts = entry.getKey().split("->", 2);
            List<Double> gaps = entry.getValue();
            double sum = 0.0;
            for (Double g : gaps) {
                sum += g;
            }
            double avgGap = gaps.isEmpty() ? 0.0 : round1(sum / gaps.size());
            edges.add(new DfgEdgeVO(parts[0], parts[1], gaps.size(), avgGap, Boolean.TRUE.equals(edgeRework.get(entry.getKey()))));
        }
        edges.sort(Comparator.comparingInt(DfgEdgeVO::frequency).reversed());

        String topBottleneck = nodes.isEmpty() ? null : nodes.get(0).nodeName();
        return new ProcessMiningDfgVO(
                processKey, windowDays, totalInstances, completedCount,
                avgCycleMin, reworkRate, topBottleneck, nodes, edges);
    }

    private static double resolveTaskMinutes(WorkflowProcessMiningMapper.TaskTraceRow row) {
        long ms = (row.waitMs() == null ? 0L : row.waitMs()) + (row.handleMs() == null ? 0L : row.handleMs());
        if (ms > 0L) {
            return ms / 60000.0;
        }
        if (row.createTime() != null && row.completeTime() != null) {
            return Math.max(0.0, Duration.between(row.createTime(), row.completeTime()).toMillis() / 60000.0);
        }
        return 0.0;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
