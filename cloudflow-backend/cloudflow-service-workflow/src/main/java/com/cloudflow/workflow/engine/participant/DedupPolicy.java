package com.cloudflow.workflow.engine.participant;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.enums.DedupMode;
import com.cloudflow.workflow.domain.enums.NodeType;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 全流程同人自动去重判定策略（支持 NONE / ADJACENT / KEEP_FIRST / KEEP_LAST，自动保护经办与手写签字节点）。
 */
@Component
public class DedupPolicy {

    /**
     * 判断当前审批节点在仅剩单一审批人时是否触发自动跳过。
     */
    public boolean shouldAutoSkip(DedupMode mode, NodeDef node, List<Long> assignees,
                                  Long previousNodeApproverId, Set<Long> historicalApproverIds,
                                  Set<Long> upcomingApproverIds) {
        if (mode == null || mode == DedupMode.NONE || node == null || assignees == null || assignees.size() != 1) {
            return false;
        }
        // 经办办理节点与强制手写电子签名节点受保护，禁止静默跳过
        NodeType nodeType = NodeType.parse(node.getType());
        if (nodeType == NodeType.HANDLING) {
            return false;
        }
        NodeConfig cfg = node.getConfig();
        if (cfg != null && cfg.getVerification() != null
                && Boolean.TRUE.equals(cfg.getVerification().getRequireSignature())) {
            return false;
        }
        Long onlyAssignee = assignees.get(0);
        return switch (mode) {
            case ADJACENT -> Objects.equals(onlyAssignee, previousNodeApproverId);
            case KEEP_FIRST -> historicalApproverIds != null && historicalApproverIds.contains(onlyAssignee);
            case KEEP_LAST -> upcomingApproverIds != null && upcomingApproverIds.contains(onlyAssignee);
            default -> false;
        };
    }
}
