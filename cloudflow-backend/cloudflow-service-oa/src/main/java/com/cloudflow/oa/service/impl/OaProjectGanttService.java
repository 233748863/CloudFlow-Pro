package com.cloudflow.oa.service.impl;

import com.cloudflow.oa.domain.OaProjectDependency;
import com.cloudflow.oa.domain.OaProjectTask;
import com.cloudflow.oa.service.IOaProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 项目甘特图 CPM 关键路径算法与成员资源负载分析服务。
 */
@Service
@RequiredArgsConstructor
public class OaProjectGanttService {

    private static final BigDecimal DEFAULT_MEMBER_CAPACITY_HOURS = new BigDecimal("160.00");

    private final IOaProjectService projectService;

    public record GanttBarVO(
            Long taskId,
            String taskNo,
            String subject,
            Long parentTaskId,
            boolean isMilestone,
            String status,
            Long assigneeId,
            String assigneeName,
            LocalDate plannedStart,
            LocalDate plannedEnd,
            int durationDays,
            BigDecimal plannedHours,
            BigDecimal actualHours,
            BigDecimal progress,
            int earlyStartDay,
            int earlyFinishDay,
            int lateStartDay,
            int lateFinishDay,
            int totalFloatDays,
            boolean critical) implements Serializable {
    }

    public record GanttEdgeVO(
            Long dependencyId,
            Long predecessorTaskId,
            Long successorTaskId,
            String dependencyType,
            int lagDays) implements Serializable {
    }

    public record ProjectGanttCpmVO(
            Long projectId,
            LocalDate projectStartDate,
            int criticalDurationDays,
            boolean hasCycle,
            List<Long> criticalPathTaskIds,
            List<GanttBarVO> tasks,
            List<GanttEdgeVO> dependencies) implements Serializable {
    }

    public record MemberWorkloadVO(
            Long assigneeId,
            String assigneeName,
            int taskCount,
            int criticalTaskCount,
            BigDecimal plannedHours,
            BigDecimal actualHours,
            BigDecimal capacityHours,
            double utilizationPct,
            boolean overloaded) implements Serializable {
    }

    public record ProjectWorkloadVO(
            Long projectId,
            BigDecimal totalPlannedHours,
            BigDecimal totalActualHours,
            int overloadedMemberCount,
            List<MemberWorkloadVO> members) implements Serializable {
    }

    public ProjectGanttCpmVO computeGanttCpm(Long projectId) {
        List<OaProjectTask> rawTasks = projectService.listWbsTasks(projectId);
        List<OaProjectDependency> rawDeps = projectService.listDependencies(projectId);
        return calculateCpm(projectId, rawTasks == null ? List.of() : rawTasks, rawDeps == null ? List.of() : rawDeps);
    }

    public ProjectWorkloadVO computeWorkload(Long projectId) {
        ProjectGanttCpmVO cpm = computeGanttCpm(projectId);
        return calculateWorkload(projectId, cpm.tasks());
    }

    public static ProjectGanttCpmVO calculateCpm(
            Long projectId,
            List<OaProjectTask> tasks,
            List<OaProjectDependency> deps) {
        if (tasks == null || tasks.isEmpty()) {
            return new ProjectGanttCpmVO(projectId, LocalDate.now(), 0, false, List.of(), List.of(), List.of());
        }
        Map<Long, OaProjectTask> taskById = new LinkedHashMap<>();
        LocalDate minStart = null;
        for (OaProjectTask t : tasks) {
            if (t.getTaskId() == null) {
                continue;
            }
            taskById.put(t.getTaskId(), t);
            LocalDate s = t.getPlannedStart() == null ? LocalDate.now() : t.getPlannedStart().toLocalDate();
            if (minStart == null || s.isBefore(minStart)) {
                minStart = s;
            }
        }
        if (minStart == null) {
            minStart = LocalDate.now();
        }

        Map<Long, Integer> durationMap = new HashMap<>();
        Map<Long, List<OaProjectDependency>> outgoing = new HashMap<>();
        Map<Long, List<OaProjectDependency>> incoming = new HashMap<>();
        Map<Long, Integer> inDegree = new HashMap<>();

        for (OaProjectTask t : taskById.values()) {
            int dur = computeDurationDays(t);
            durationMap.put(t.getTaskId(), dur);
            outgoing.put(t.getTaskId(), new ArrayList<>());
            incoming.put(t.getTaskId(), new ArrayList<>());
            inDegree.put(t.getTaskId(), 0);
        }

        List<GanttEdgeVO> edgeVOs = new ArrayList<>();
        if (deps != null) {
            for (OaProjectDependency d : deps) {
                if (d == null || d.getPredecessorTaskId() == null || d.getSuccessorTaskId() == null) {
                    continue;
                }
                if (!taskById.containsKey(d.getPredecessorTaskId()) || !taskById.containsKey(d.getSuccessorTaskId())) {
                    continue;
                }
                outgoing.get(d.getPredecessorTaskId()).add(d);
                incoming.get(d.getSuccessorTaskId()).add(d);
                inDegree.put(d.getSuccessorTaskId(), inDegree.get(d.getSuccessorTaskId()) + 1);
                edgeVOs.add(new GanttEdgeVO(
                        d.getDependencyId(),
                        d.getPredecessorTaskId(),
                        d.getSuccessorTaskId(),
                        d.getDependencyType() == null ? "FS" : d.getDependencyType(),
                        d.getLagDays() == null ? 0 : d.getLagDays()));
            }
        }

        // Kahn 拓扑排序（自动检测环依赖）
        Deque<Long> queue = new ArrayDeque<>();
        for (Map.Entry<Long, Integer> e : inDegree.entrySet()) {
            if (e.getValue() == 0) {
                queue.add(e.getKey());
            }
        }
        List<Long> topo = new ArrayList<>();
        while (!queue.isEmpty()) {
            Long curr = queue.poll();
            topo.add(curr);
            for (OaProjectDependency edge : outgoing.get(curr)) {
                Long succ = edge.getSuccessorTaskId();
                int nextDeg = inDegree.get(succ) - 1;
                inDegree.put(succ, nextDeg);
                if (nextDeg == 0) {
                    queue.add(succ);
                }
            }
        }
        boolean hasCycle = topo.size() < taskById.size();
        if (hasCycle) {
            for (Long id : taskById.keySet()) {
                if (!topo.contains(id)) {
                    topo.add(id);
                }
            }
        }

        // Forward Pass: ES & EF
        Map<Long, Integer> es = new HashMap<>();
        Map<Long, Integer> ef = new HashMap<>();
        int projectFinish = 0;
        for (Long id : topo) {
            OaProjectTask task = taskById.get(id);
            LocalDate startDate = task.getPlannedStart() == null ? minStart : task.getPlannedStart().toLocalDate();
            int baseStart = (int) Math.max(0L, ChronoUnit.DAYS.between(minStart, startDate));
            int earlyStart = incoming.get(id).isEmpty() ? baseStart : 0;
            for (OaProjectDependency edge : incoming.get(id)) {
                Long pred = edge.getPredecessorTaskId();
                int lag = edge.getLagDays() == null ? 0 : edge.getLagDays();
                String depType = edge.getDependencyType() == null ? "FS" : edge.getDependencyType().toUpperCase();
                int predEs = es.getOrDefault(pred, 0);
                int predEf = ef.getOrDefault(pred, durationMap.getOrDefault(pred, 1));
                int candidateStart;
                if ("SS".equals(depType)) {
                    candidateStart = predEs + lag;
                } else if ("FF".equals(depType)) {
                    candidateStart = predEf + lag - durationMap.get(id);
                } else {
                    candidateStart = predEf + lag;
                }
                if (candidateStart > earlyStart) {
                    earlyStart = candidateStart;
                }
            }
            earlyStart = Math.max(0, earlyStart);
            int earlyFinish = earlyStart + durationMap.get(id);
            es.put(id, earlyStart);
            ef.put(id, earlyFinish);
            if (earlyFinish > projectFinish) {
                projectFinish = earlyFinish;
            }
        }

        // Backward Pass: LS & LF
        Map<Long, Integer> ls = new HashMap<>();
        Map<Long, Integer> lf = new HashMap<>();
        for (int i = topo.size() - 1; i >= 0; i--) {
            Long id = topo.get(i);
            int dur = durationMap.get(id);
            int lateFinish = projectFinish;
            for (OaProjectDependency edge : outgoing.get(id)) {
                Long succ = edge.getSuccessorTaskId();
                int lag = edge.getLagDays() == null ? 0 : edge.getLagDays();
                String depType = edge.getDependencyType() == null ? "FS" : edge.getDependencyType().toUpperCase();
                int succLs = ls.getOrDefault(succ, projectFinish);
                int succLf = lf.getOrDefault(succ, projectFinish);
                int candidateFinish;
                if ("SS".equals(depType)) {
                    candidateFinish = succLs - lag + dur;
                } else if ("FF".equals(depType)) {
                    candidateFinish = succLf - lag;
                } else {
                    candidateFinish = succLs - lag;
                }
                if (candidateFinish < lateFinish) {
                    lateFinish = candidateFinish;
                }
            }
            int lateStart = lateFinish - dur;
            lf.put(id, lateFinish);
            ls.put(id, lateStart);
        }

        List<GanttBarVO> bars = new ArrayList<>();
        List<Long> criticalPathIds = new ArrayList<>();
        for (Long id : topo) {
            OaProjectTask t = taskById.get(id);
            int earlyStart = es.get(id);
            int earlyFinish = ef.get(id);
            int lateStart = ls.get(id);
            int lateFinish = lf.get(id);
            int totalFloat = Math.max(0, lateStart - earlyStart);
            boolean critical = !hasCycle && totalFloat == 0;
            if (critical) {
                criticalPathIds.add(id);
            }
            LocalDate ps = t.getPlannedStart() == null ? minStart.plusDays(earlyStart) : t.getPlannedStart().toLocalDate();
            LocalDate pe = t.getPlannedEnd() == null ? ps.plusDays(Math.max(1, durationMap.get(id))) : t.getPlannedEnd().toLocalDate();
            bars.add(new GanttBarVO(
                    id,
                    t.getTaskNo(),
                    t.getSubject(),
                    t.getParentTaskId(),
                    Integer.valueOf(1).equals(t.getIsMilestoneFlag()),
                    t.getStatus(),
                    t.getAssigneeId(),
                    t.getAssigneeName(),
                    ps,
                    pe,
                    durationMap.get(id),
                    t.getPlannedHours() == null ? BigDecimal.ZERO : t.getPlannedHours(),
                    t.getActualHours() == null ? BigDecimal.ZERO : t.getActualHours(),
                    t.getProgress() == null ? BigDecimal.ZERO : t.getProgress(),
                    earlyStart,
                    earlyFinish,
                    lateStart,
                    lateFinish,
                    totalFloat,
                    critical));
        }

        return new ProjectGanttCpmVO(projectId, minStart, projectFinish, hasCycle, criticalPathIds, bars, edgeVOs);
    }

    public static ProjectWorkloadVO calculateWorkload(Long projectId, List<GanttBarVO> bars) {
        Map<String, List<GanttBarVO>> grouped = new LinkedHashMap<>();
        BigDecimal totalPlanned = BigDecimal.ZERO;
        BigDecimal totalActual = BigDecimal.ZERO;
        for (GanttBarVO bar : bars) {
            BigDecimal ph = bar.plannedHours() == null ? BigDecimal.ZERO : bar.plannedHours();
            BigDecimal ah = bar.actualHours() == null ? BigDecimal.ZERO : bar.actualHours();
            totalPlanned = totalPlanned.add(ph);
            totalActual = totalActual.add(ah);
            String key = bar.assigneeId() == null ? "UNASSIGNED" : String.valueOf(bar.assigneeId());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(bar);
        }
        List<MemberWorkloadVO> members = new ArrayList<>();
        int overloadedCount = 0;
        for (List<GanttBarVO> list : grouped.values()) {
            GanttBarVO first = list.get(0);
            BigDecimal planned = BigDecimal.ZERO;
            BigDecimal actual = BigDecimal.ZERO;
            int criticalCount = 0;
            for (GanttBarVO b : list) {
                planned = planned.add(b.plannedHours() == null ? BigDecimal.ZERO : b.plannedHours());
                actual = actual.add(b.actualHours() == null ? BigDecimal.ZERO : b.actualHours());
                if (b.critical()) {
                    criticalCount++;
                }
            }
            double util = planned.multiply(BigDecimal.valueOf(100))
                    .divide(DEFAULT_MEMBER_CAPACITY_HOURS, 1, RoundingMode.HALF_UP)
                    .doubleValue();
            boolean overloaded = planned.compareTo(DEFAULT_MEMBER_CAPACITY_HOURS) > 0;
            if (overloaded) {
                overloadedCount++;
            }
            members.add(new MemberWorkloadVO(
                    first.assigneeId(),
                    first.assigneeName() == null ? "未分配成员" : first.assigneeName(),
                    list.size(),
                    criticalCount,
                    planned,
                    actual,
                    DEFAULT_MEMBER_CAPACITY_HOURS,
                    util,
                    overloaded));
        }
        return new ProjectWorkloadVO(projectId, totalPlanned, totalActual, overloadedCount, members);
    }

    private static int computeDurationDays(OaProjectTask t) {
        if (Integer.valueOf(1).equals(t.getIsMilestoneFlag())) {
            return 0;
        }
        if (t.getPlannedStart() != null && t.getPlannedEnd() != null) {
            long days = ChronoUnit.DAYS.between(t.getPlannedStart().toLocalDate(), t.getPlannedEnd().toLocalDate());
            return (int) Math.max(1L, days + 1L);
        }
        if (t.getPlannedHours() != null && t.getPlannedHours().compareTo(BigDecimal.ZERO) > 0) {
            return Math.max(1, t.getPlannedHours().divide(BigDecimal.valueOf(8), 0, RoundingMode.CEILING).intValue());
        }
        return 1;
    }
}
