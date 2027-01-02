package com.cloudflow.oa.service.impl;

import com.cloudflow.oa.domain.OaProjectDependency;
import com.cloudflow.oa.domain.OaProjectTask;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OaPhase3GanttTest {

    @Test
    void computesCriticalPathFloatAndWorkloadOverload() {
        LocalDateTime base = LocalDateTime.of(2027, 1, 1, 9, 0);

        OaProjectTask t1 = task(1L, "需求评审", base, base.plusDays(4), 40, 10L, "张工");
        OaProjectTask t2 = task(2L, "核心后端开发", base.plusDays(5), base.plusDays(14), 140, 10L, "张工");
        OaProjectTask t3 = task(3L, "UI切图", base.plusDays(5), base.plusDays(7), 24, 20L, "李设计");
        OaProjectTask t4 = task(4L, "联调上线", base.plusDays(15), base.plusDays(17), 32, 20L, "李设计");

        OaProjectDependency d1 = dep(1L, 1L, 2L, "FS", 0);
        OaProjectDependency d2 = dep(2L, 1L, 3L, "FS", 0);
        OaProjectDependency d3 = dep(3L, 2L, 4L, "FS", 0);
        OaProjectDependency d4 = dep(4L, 3L, 4L, "FS", 0);

        OaProjectGanttService.ProjectGanttCpmVO cpm = OaProjectGanttService.calculateCpm(
                99L, List.of(t1, t2, t3, t4), List.of(d1, d2, d3, d4));
        assertFalse(cpm.hasCycle());
        // 关键路径: t1(5d) -> t2(10d) -> t4(3d) = 18d；t3(3d) 浮动 7d 非关键
        assertEquals(18, cpm.criticalDurationDays());
        assertEquals(List.of(1L, 2L, 4L), cpm.criticalPathTaskIds());
        OaProjectGanttService.GanttBarVO bar3 = cpm.tasks().stream().filter(b -> b.taskId().equals(3L)).findFirst().orElseThrow();
        assertFalse(bar3.critical());
        assertEquals(7, bar3.totalFloatDays());

        OaProjectGanttService.ProjectWorkloadVO wl = OaProjectGanttService.calculateWorkload(99L, cpm.tasks());
        // 张工 40 + 140 = 180h > 160h -> 超载
        assertEquals(1, wl.overloadedMemberCount());
        OaProjectGanttService.MemberWorkloadVO zhang = wl.members().stream()
                .filter(m -> Long.valueOf(10L).equals(m.assigneeId())).findFirst().orElseThrow();
        assertTrue(zhang.overloaded());
        assertEquals(new BigDecimal("180"), zhang.plannedHours());
    }

    private static OaProjectTask task(Long id, String name, LocalDateTime s, LocalDateTime e, int hrs, Long uid, String uname) {
        OaProjectTask t = new OaProjectTask();
        t.setTaskId(id);
        t.setTaskNo("T-" + id);
        t.setSubject(name);
        t.setPlannedStart(s);
        t.setPlannedEnd(e);
        t.setPlannedHours(BigDecimal.valueOf(hrs));
        t.setAssigneeId(uid);
        t.setAssigneeName(uname);
        t.setStatus("IN_PROGRESS");
        return t;
    }

    private static OaProjectDependency dep(Long id, Long pred, Long succ, String type, int lag) {
        OaProjectDependency d = new OaProjectDependency();
        d.setDependencyId(id);
        d.setPredecessorTaskId(pred);
        d.setSuccessorTaskId(succ);
        d.setDependencyType(type);
        d.setLagDays(lag);
        return d;
    }
}
