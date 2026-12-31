package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import java.util.List;

/**
 * 13 类正交工作流节点执行器 SPI。
 */
public interface NodeExecutor {

    NodeType supportedType();

    /**
     * 执行单个节点并返回后续流转指令。
     */
    ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey);

    record ExecutionOutcome(boolean waitForExternal, List<EdgeDef> nextEdges, boolean terminated, String endStatus) {

        public static ExecutionOutcome waitHere() {
            return new ExecutionOutcome(true, List.of(), false, null);
        }

        public static ExecutionOutcome proceed(List<EdgeDef> edges) {
            return new ExecutionOutcome(false, edges != null ? edges : List.of(), false, null);
        }

        public static ExecutionOutcome finish(String endStatus) {
            return new ExecutionOutcome(false, List.of(), true, endStatus);
        }
    }
}
