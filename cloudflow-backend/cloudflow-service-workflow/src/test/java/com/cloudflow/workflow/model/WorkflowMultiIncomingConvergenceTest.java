package com.cloudflow.workflow.model;

import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.service.WorkflowRejectPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowMultiIncomingConvergenceTest {

    private final WorkflowGraphModelResolver resolver = new WorkflowGraphModelResolver();

    @Test
    void asymmetricMultiBranchConvergenceWithMultipleOutgoingIsSupported() {
        String modelJson = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "route1", "type": "GATEWAY", "title": "金额路由"},
                    {"id": "b1", "type": "APPROVAL", "title": "部门主管审批", "approverType": "DEPT_LEADER"},
                    {"id": "b2", "type": "APPROVAL", "title": "财务初审", "approverType": "USER", "approverValue": "2"},
                    {"id": "b3", "type": "APPROVAL", "title": "特批直通", "approverType": "USER", "approverValue": "3"},
                    {"id": "merge_review", "type": "APPROVAL", "title": "合规复核汇聚", "approverType": "USER", "approverValue": "4", "branchStrategy": "EXCLUSIVE"},
                    {"id": "vp_approve", "type": "APPROVAL", "title": "副总终审", "approverType": "USER", "approverValue": "5"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "route1"},
                    {"id": "e2", "source": "route1", "target": "b1", "condition": "amount >= 1000 && amount < 5000"},
                    {"id": "e3", "source": "route1", "target": "b2", "condition": "amount >= 5000"},
                    {"id": "e4", "source": "route1", "target": "b3", "isDefault": true},
                    {"id": "e5", "source": "b1", "target": "merge_review"},
                    {"id": "e6", "source": "b2", "target": "merge_review"},
                    {"id": "e7", "source": "merge_review", "target": "vp_approve", "condition": "amount >= 10000"},
                    {"id": "e8", "source": "merge_review", "target": "end", "isDefault": true},
                    {"id": "e9", "source": "vp_approve", "target": "end"},
                    {"id": "e10", "source": "b3", "target": "end"}
                  ]
                }
                """;

        WorkflowRuntimeGraph graph = resolver.parseRuntimeGraph(modelJson);
        assertEquals(2, graph.getIncomingEdges("merge_review").size());
        assertEquals(2, graph.getOutgoingEdges("merge_review").size());
        assertDoesNotThrow(() -> WorkflowRejectPolicy.assertUpstream(graph, "merge_review", "b1"));
        assertDoesNotThrow(() -> WorkflowRejectPolicy.assertUpstream(graph, "merge_review", "b2"));
        assertThrows(WorkflowException.class, () -> WorkflowRejectPolicy.assertUpstream(graph, "merge_review", "b3"));
    }

    @Test
    void nestedExclusiveRoutersConvergingAcrossLevelsIsSupported() {
        String modelJson = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "r1", "type": "ROUTE", "title": "一级路由"},
                    {"id": "r2", "type": "ROUTE", "title": "二级路由"},
                    {"id": "a1", "type": "APPROVAL", "title": "一线审批", "approverType": "USER", "approverValue": "1"},
                    {"id": "a2", "type": "APPROVAL", "title": "二线审批", "approverType": "USER", "approverValue": "2"},
                    {"id": "a3", "type": "APPROVAL", "title": "专项审批", "approverType": "USER", "approverValue": "3"},
                    {"id": "shared_cc", "type": "CC", "title": "归档抄送"},
                    {"id": "final_approve", "type": "APPROVAL", "title": "财务归档确认", "approverType": "USER", "approverValue": "4"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "r1"},
                    {"id": "e2", "source": "r1", "target": "r2", "condition": "type == 'COMPLEX'"},
                    {"id": "e3", "source": "r1", "target": "a3", "isDefault": true},
                    {"id": "e4", "source": "r2", "target": "a1", "condition": "amount >= 5000"},
                    {"id": "e5", "source": "r2", "target": "a2", "isDefault": true},
                    {"id": "e6", "source": "a1", "target": "shared_cc"},
                    {"id": "e7", "source": "a3", "target": "shared_cc"},
                    {"id": "e8", "source": "shared_cc", "target": "final_approve"},
                    {"id": "e9", "source": "final_approve", "target": "end"},
                    {"id": "e10", "source": "a2", "target": "end"}
                  ]
                }
                """;

        WorkflowRuntimeGraph graph = resolver.parseRuntimeGraph(modelJson);
        assertEquals(2, graph.getIncomingEdges("shared_cc").size());
        assertEquals(1, graph.getOutgoingEdges("shared_cc").size());
    }

    @Test
    void exclusiveConvergenceInsideSingleParallelBranchWorksWhileCrossParallelBranchMergeFails() {
        String validParallelWithInnerMerge = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "p_split", "type": "PARALLEL", "title": "并行会审", "joinNodeKey": "p_join"},
                    {"id": "inner_route", "type": "ROUTE", "title": "法务分流"},
                    {"id": "legal_std", "type": "APPROVAL", "title": "标准法务", "approverType": "USER", "approverValue": "1"},
                    {"id": "legal_vip", "type": "APPROVAL", "title": "高级法务", "approverType": "USER", "approverValue": "2"},
                    {"id": "legal_merge", "type": "APPROVAL", "title": "法务归口", "approverType": "USER", "approverValue": "3"},
                    {"id": "finance_check", "type": "APPROVAL", "title": "财务审批", "approverType": "USER", "approverValue": "4"},
                    {"id": "p_join", "type": "APPROVAL", "title": "汇总审批", "approverType": "USER", "approverValue": "5"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "p_split"},
                    {"id": "e2", "source": "p_split", "target": "inner_route"},
                    {"id": "e3", "source": "p_split", "target": "finance_check"},
                    {"id": "e4", "source": "inner_route", "target": "legal_vip", "condition": "amount >= 100000"},
                    {"id": "e5", "source": "inner_route", "target": "legal_std", "isDefault": true},
                    {"id": "e6", "source": "legal_vip", "target": "legal_merge"},
                    {"id": "e7", "source": "legal_std", "target": "legal_merge"},
                    {"id": "e8", "source": "legal_merge", "target": "p_join"},
                    {"id": "e9", "source": "finance_check", "target": "p_join"},
                    {"id": "e10", "source": "p_join", "target": "end"}
                  ]
                }
                """;
        WorkflowRuntimeGraph graph = resolver.parseRuntimeGraph(validParallelWithInnerMerge);
        assertEquals(2, graph.getIncomingEdges("legal_merge").size());
        assertEquals(2, graph.getIncomingEdges("p_join").size());

        String illegalCrossParallelMerge = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "p_split", "type": "PARALLEL", "title": "并行分流", "joinNodeKey": "p_join"},
                    {"id": "b1", "type": "APPROVAL", "title": "分支1", "approverType": "USER", "approverValue": "1"},
                    {"id": "b2", "type": "APPROVAL", "title": "分支2", "approverType": "USER", "approverValue": "2"},
                    {"id": "early_merge", "type": "APPROVAL", "title": "提前相交", "approverType": "USER", "approverValue": "3"},
                    {"id": "p_join", "type": "APPROVAL", "title": "汇合", "approverType": "USER", "approverValue": "4"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "p_split"},
                    {"id": "e2", "source": "p_split", "target": "b1"},
                    {"id": "e3", "source": "p_split", "target": "b2"},
                    {"id": "e4", "source": "b1", "target": "early_merge"},
                    {"id": "e5", "source": "b2", "target": "early_merge"},
                    {"id": "e6", "source": "early_merge", "target": "p_join"},
                    {"id": "e7", "source": "p_join", "target": "end"}
                  ]
                }
                """;
        WorkflowException crossError = assertThrows(WorkflowException.class,
                () -> resolver.parseRuntimeGraph(illegalCrossParallelMerge));
        assertTrue(crossError.getMessage().contains("分支在配对汇聚点前相交")
                || crossError.getMessage().contains("连线跨入其他网关分支"));
    }

    @Test
    void cyclesStartIncomingAndDeadEndsAreRejected() {
        String cycleJson = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "n1", "type": "APPROVAL", "title": "一审", "approverType": "USER", "approverValue": "1"},
                    {"id": "n2", "type": "APPROVAL", "title": "二审", "approverType": "USER", "approverValue": "2", "branchStrategy": "EXCLUSIVE"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "n1"},
                    {"id": "e2", "source": "n1", "target": "n2"},
                    {"id": "e3", "source": "n2", "target": "n1", "condition": "retry == true"},
                    {"id": "e4", "source": "n2", "target": "end", "isDefault": true}
                  ]
                }
                """;
        WorkflowException cycleError = assertThrows(WorkflowException.class,
                () -> resolver.parseRuntimeGraph(cycleJson));
        assertTrue(cycleError.getMessage().contains("环路"));

        String startIncomingJson = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "n1", "type": "APPROVAL", "title": "一审", "approverType": "USER", "approverValue": "1"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "n1"},
                    {"id": "e2", "source": "n1", "target": "start", "condition": "retry == true"},
                    {"id": "e3", "source": "n1", "target": "end", "isDefault": true}
                  ]
                }
                """;
        WorkflowException startError = assertThrows(WorkflowException.class,
                () -> resolver.parseRuntimeGraph(startIncomingJson));
        assertTrue(startError.getMessage().contains("开始节点(START)不能配置入边"));

        String deadEndJson = """
                {
                  "nodes": [
                    {"id": "start", "type": "START", "title": "发起"},
                    {"id": "r1", "type": "ROUTE", "title": "分流"},
                    {"id": "dead", "type": "APPROVAL", "title": "死胡同", "approverType": "USER", "approverValue": "1"},
                    {"id": "ok", "type": "APPROVAL", "title": "正常节点", "approverType": "USER", "approverValue": "2"},
                    {"id": "end", "type": "END", "title": "结束"}
                  ],
                  "edges": [
                    {"id": "e1", "source": "start", "target": "r1"},
                    {"id": "e2", "source": "r1", "target": "dead", "condition": "x == 1"},
                    {"id": "e3", "source": "r1", "target": "ok", "isDefault": true},
                    {"id": "e4", "source": "ok", "target": "end"}
                  ]
                }
                """;
        WorkflowException deadEndError = assertThrows(WorkflowException.class,
                () -> resolver.parseRuntimeGraph(deadEndJson));
        assertTrue(deadEndError.getMessage().contains("死胡同"));
    }
}
