package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.sandbox.GroovyWhitelistSandbox;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 安全脚本节点执行器（强制通过 Groovy 白名单沙箱与 2 秒超时保护）。
 */
@Component
@RequiredArgsConstructor
public class ScriptNodeExecutor implements NodeExecutor {

    private final GroovyWhitelistSandbox groovySandbox;

    @Override
    public NodeType supportedType() {
        return NodeType.SCRIPT;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        if (cfg.getScriptBody() != null && !cfg.getScriptBody().isBlank()) {
            Object output = groovySandbox.execute(cfg.getScriptBody(), ctx.mergedVariables());
            if (cfg.getOutputVariable() != null && !cfg.getOutputVariable().isBlank()) {
                ctx.getFormData().put(cfg.getOutputVariable().trim(), output);
            }
        }
        return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
    }
}
