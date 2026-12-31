package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.service.callback.HttpTriggerAsyncExecutor;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * HTTP 触发器节点执行器：严格在事务提交且释放实例锁之后异步外调，彻底杜绝网络 I/O 阻塞数据库连接池。
 */
@Component
@RequiredArgsConstructor
public class HttpTriggerNodeExecutor implements NodeExecutor {

    private final SafeExpressionEvaluator expressionEvaluator;
    private final HttpTriggerAsyncExecutor httpTriggerAsyncExecutor;

    @Override
    public NodeType supportedType() {
        return NodeType.HTTP_TRIGGER;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        WfInstance instance = ctx.getInstance();
        Map<String, Object> vars = ctx.mergedVariables();
        String url = expressionEvaluator.renderTemplate(cfg.getHttpUrl(), vars);
        String body = expressionEvaluator.renderTemplate(cfg.getBodyTemplate(), vars);
        int timeoutMs = cfg.getTimeoutMs() != null ? cfg.getTimeoutMs() : 5000;
        int attempt = execution.getAttemptNo() != null ? execution.getAttemptNo() : 1;

        Runnable triggerTask = () -> httpTriggerAsyncExecutor.executeAsync(
                instance.getTenantId(), instance.getInstanceId(), node.getId(), attempt,
                cfg.getHttpMethod(), url, cfg.getSecretAlias(), cfg.getHeaders(),
                body, timeoutMs, cfg.getFailurePolicy());

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    triggerTask.run();
                }
            });
        } else {
            triggerTask.run();
        }
        return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
    }
}
