package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.gateway.GatewayCoordinator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 并行网关执行器（自动处理分流 Fork 与多入边汇聚 Join）。
 */
@Component
@RequiredArgsConstructor
public class ParallelGatewayExecutor implements NodeExecutor {

    private final GatewayCoordinator gatewayCoordinator;

    @Override
    public NodeType supportedType() {
        return NodeType.PARALLEL_GATEWAY;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        WfInstance instance = ctx.getInstance();
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        if (ctx.getGraph().incomingEdges(node.getId()).size() >= 2) {
            boolean released = gatewayCoordinator.arriveAndCheckRelease(
                    instance.getTenantId(), instance.getInstanceId(), node.getId(), incomingBranchKey, cfg.getJoinStrategy());
            if (!released) {
                return ExecutionOutcome.waitHere();
            }
        }
        List<EdgeDef> outgoing = ctx.getGraph().outgoingEdges(node.getId());
        if (outgoing.size() >= 2) {
            gatewayCoordinator.registerFork(
                    instance.getTenantId(), instance.getInstanceId(), node.getId(), "PARALLEL", outgoing, ctx.getGraph());
        }
        return ExecutionOutcome.proceed(outgoing);
    }
}
