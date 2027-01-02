package com.cloudflow.workflow.service.analytics;

import com.cloudflow.workflow.mapper.WorkflowProcessMiningMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowPhase3MiningTest {

    @Test
    void buildsDfgBottleneckAndReworkStatisticsFromTaskTraces() {
        LocalDateTime t0 = LocalDateTime.of(2027, 1, 1, 9, 0);
        List<WorkflowProcessMiningMapper.TaskTraceRow> tasks = List.of(
                new WorkflowProcessMiningMapper.TaskTraceRow("i1", "oa_expense", "mgr", "部门主管", "COMPLETED", 600_000L, 600_000L, 0, t0, t0.plusMinutes(20)),
                new WorkflowProcessMiningMapper.TaskTraceRow("i1", "oa_expense", "fin", "财务复核", "REJECTED", 7_200_000L, 1_800_000L, 1, t0.plusMinutes(25), t0.plusMinutes(175)),
                new WorkflowProcessMiningMapper.TaskTraceRow("i1", "oa_expense", "mgr", "部门主管", "COMPLETED", 300_000L, 300_000L, 0, t0.plusMinutes(180), t0.plusMinutes(190)),
                new WorkflowProcessMiningMapper.TaskTraceRow("i2", "oa_expense", "mgr", "部门主管", "COMPLETED", 300_000L, 300_000L, 0, t0, t0.plusMinutes(10)),
                new WorkflowProcessMiningMapper.TaskTraceRow("i2", "oa_expense", "fin", "财务复核", "COMPLETED", 3_600_000L, 600_000L, 0, t0.plusMinutes(12), t0.plusMinutes(82))
        );
        List<WorkflowProcessMiningMapper.InstanceCycleRow> instances = List.of(
                new WorkflowProcessMiningMapper.InstanceCycleRow("i1", "oa_expense", "COMPLETED", 12_000_000L),
                new WorkflowProcessMiningMapper.InstanceCycleRow("i2", "oa_expense", "COMPLETED", 6_000_000L)
        );

        WorkflowProcessMiningService.ProcessMiningDfgVO dfg =
                WorkflowProcessMiningService.buildDfg("oa_expense", 30, tasks, instances);
        assertEquals(2, dfg.totalInstances());
        assertEquals(2, dfg.completedInstances());
        assertEquals(150.0, dfg.avgCycleTimeMinutes());
        // i1 发生了返工(mgr 出现2次)，i2 未返工 -> 50.0%
        assertEquals(50.0, dfg.reworkRatePct());
        assertEquals("财务复核", dfg.topBottleneckNodeName());
        assertTrue(dfg.edges().stream().anyMatch(e -> "mgr".equals(e.sourceNodeKey()) && "fin".equals(e.targetNodeKey()) && e.frequency() == 2));
    }
}
