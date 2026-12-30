package com.cloudflow.workflow.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cloudflow.workflow.domain.WfNodeConfig;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class WorkflowDesignerContractTest {

    private final WorkflowGraphModelResolver resolver = new WorkflowGraphModelResolver();

    @Test
    void designerSerializedAdvancedNodesPassBackendResolverAndValidator() {
        String modelJson = """
                {
                  "version": 2,
                  "nodes": [
                    { "id": "start_1", "type": "START", "title": "发起申请", "x": 220, "y": 40, "properties": {} },
                    {
                      "id": "appr_multi",
                      "type": "APPROVAL",
                      "title": "多级主管审批",
                      "approverType": "MULTI_LEVEL_MANAGER",
                      "directorLevel": 3,
                      "directorFallback": "TOP_LEVEL",
                      "rejectStrategy": "TO_INITIATOR",
                      "approveSelf": "TO_DIRECT_LEADER",
                      "slaHours": 24,
                      "slaAction": "AUTO_PASS",
                      "allowAddSign": true,
                      "allowReduceSign": false,
                      "allowDelegate": true,
                      "allowEdit": true
                    },
                    {
                      "id": "appr_weight",
                      "type": "APPROVAL",
                      "title": "票签会签节点",
                      "approverType": "USER",
                      "approverValue": "101,102",
                      "signType": "WEIGHT",
                      "weightSource": "BY_CONFIG",
                      "passWeight": 2.5,
                      "assigneeWeights": [
                        { "userId": 101, "weight": 2.0 },
                        { "userId": 102, "weight": 1.0 }
                      ],
                      "rejectStrategy": "TO_SPECIFIED_NODE",
                      "rejectToNodeKey": "appr_multi",
                      "approveSelf": "ALLOW"
                    },
                    {
                      "id": "appr_select",
                      "type": "APPROVAL",
                      "title": "发起人自选节点",
                      "approverType": "INITIATOR_SELECTED",
                      "allowSelection": true,
                      "selectableScope": { "deptIds": [10, 20], "roleIds": [2] },
                      "rejectStrategy": "TO_PREVIOUS_NODE",
                      "approveSelf": "AUTO_SKIP"
                    },
                    {
                      "id": "appr_var",
                      "type": "APPROVAL",
                      "title": "表单字段选人",
                      "approverType": "VARIABLE_USER",
                      "approverValue": "approverIds",
                      "rejectStrategy": "TERMINATE",
                      "approveSelf": "TO_DEPT_MANAGER"
                    },
                    { "id": "end_1", "type": "END", "title": "结束", "x": 220, "y": 800, "properties": {} }
                  ],
                  "edges": [
                    { "id": "e1", "source": "start_1", "target": "appr_multi" },
                    { "id": "e2", "source": "appr_multi", "target": "appr_weight" },
                    { "id": "e3", "source": "appr_weight", "target": "appr_select" },
                    { "id": "e4", "source": "appr_select", "target": "appr_var" },
                    { "id": "e5", "source": "appr_var", "target": "end_1" }
                  ]
                }
                """;

        WorkflowRuntimeGraph graph = resolver.parseRuntimeGraph(modelJson);
        WorkflowNodeConfigValidator.validateForSave(graph);
        WorkflowNodeConfigValidator.validate(graph);

        WfNodeConfig multi = graph.getNode("appr_multi");
        assertNotNull(multi);
        assertEquals("MULTI_LEVEL_MANAGER", multi.getApproverType());
        assertEquals(3, multi.getDirectorLevel());
        assertEquals("TOP_LEVEL", multi.getDirectorFallback());
        assertEquals("TO_DIRECT_LEADER", multi.getApproveSelf());
        assertEquals(24, multi.getSlaHours());
        assertEquals("AUTO_PASS", multi.getSlaAction());
        assertTrue(Boolean.TRUE.equals(multi.getAllowEdit()));

        WfNodeConfig weight = graph.getNode("appr_weight");
        assertNotNull(weight);
        assertEquals("WEIGHT", weight.getSignType());
        assertEquals("BY_CONFIG", weight.getWeightSource());
        assertEquals(0, new BigDecimal("2.5").compareTo(weight.getPassWeight()));
        assertEquals("TO_SPECIFIED_NODE", weight.getRejectStrategy());
        assertEquals("appr_multi", weight.getRejectToNodeKey());

        WfNodeConfig select = graph.getNode("appr_select");
        assertNotNull(select);
        assertEquals("INITIATOR_SELECTED", select.getApproverType());
        assertNotNull(select.getSelectableScope());

        WfNodeConfig variable = graph.getNode("appr_var");
        assertNotNull(variable);
        assertEquals("VARIABLE_USER", variable.getApproverType());
        assertEquals("approverIds", variable.getApproverValue());
    }
}
