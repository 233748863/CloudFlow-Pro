package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.enums.SignMode;
import com.cloudflow.workflow.domain.enums.TaskKind;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.participant.ParticipantResolver;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 经办/办理节点执行器（用于财务打款上传回单、行政盖章登记、IT 开账号等非审批办理环节，受去重保护）。
 */
@Component
@RequiredArgsConstructor
public class HandlingNodeExecutor implements NodeExecutor {

    private final ParticipantResolver participantResolver;
    private final ApprovalNodeExecutor approvalNodeExecutor;

    @Override
    public NodeType supportedType() {
        return NodeType.HANDLING;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        WfInstance instance = ctx.getInstance();
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        List<Long> handlers = participantResolver.resolve(
                instance.getTenantId(), node, instance.getStartUserId(), instance.getStartDeptId(),
                ctx.mergedVariables(), ctx.getInitiatorSelected(), ctx.getGovernance());
        if (handlers.isEmpty()) {
            String policy = cfg.getEmptyAssigneePolicy();
            if ("TRANSFER_ADMIN".equalsIgnoreCase(policy) || "ESCALATE_ADMIN".equalsIgnoreCase(policy)
                    || "FALLBACK_ADMIN".equalsIgnoreCase(policy) || "ASSIGN_ADMIN".equalsIgnoreCase(policy)) {
                handlers = approvalNodeExecutor.resolveFallbackAdmins(ctx);
            }
        }
        if (handlers.isEmpty()) {
            throw WorkflowException.validationError("经办办理节点「" + node.getTitle() + "」未找到有效办理人");
        }
        approvalNodeExecutor.createTasks(ctx, node, execution, cfg, TaskKind.HANDLING,
                handlers.size() > 1 ? SignMode.ANY : SignMode.SINGLE, null, handlers);
        return ExecutionOutcome.waitHere();
    }
}
