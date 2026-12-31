package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import org.springframework.stereotype.Component;

@Component
public class EndNodeExecutor implements NodeExecutor {

    @Override
    public NodeType supportedType() {
        return NodeType.END;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        return ExecutionOutcome.finish(InstanceStatus.PASSED.name());
    }
}
