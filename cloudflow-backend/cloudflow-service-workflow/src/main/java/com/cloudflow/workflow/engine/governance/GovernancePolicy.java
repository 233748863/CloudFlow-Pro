package com.cloudflow.workflow.engine.governance;

import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.exception.WorkflowException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 声明式参与人治理策略（统一执行回避人校验、冻结审批人保护、定义摘要防篡改校验）。
 */
@Component
@RequiredArgsConstructor
public class GovernancePolicy {

    private final ObjectMapper objectMapper;

    public GovernanceContract parse(String governanceJson) {
        if (governanceJson == null || governanceJson.isBlank()) {
            return new GovernanceContract();
        }
        try {
            GovernanceContract contract = objectMapper.readValue(governanceJson, GovernanceContract.class);
            return contract != null ? contract : new GovernanceContract();
        } catch (Exception ex) {
            return new GovernanceContract();
        }
    }

    public String serialize(GovernanceContract contract) {
        if (contract == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(contract);
        } catch (Exception ex) {
            throw WorkflowException.invalidState("序列化治理契约失败: " + ex.getMessage());
        }
    }

    public void verifyDefinitionIntegrity(GovernanceContract contract, String actualDefId, String actualModelDigest) {
        if (contract == null) {
            return;
        }
        if (contract.getExpectedDefinitionId() != null && !contract.getExpectedDefinitionId().isBlank()
                && !Objects.equals(contract.getExpectedDefinitionId(), actualDefId)) {
            throw WorkflowException.conflict("目标流程定义与调用方锁定的 definitionId 不一致，发起已中止");
        }
        if (contract.getExpectedModelDigest() != null && !contract.getExpectedModelDigest().isBlank()
                && !Objects.equals(contract.getExpectedModelDigest(), actualModelDigest)) {
            throw WorkflowException.conflict("目标流程版本摘要已变更，未通过防篡改校验");
        }
    }

    public List<Long> getFrozenAssignees(GovernanceContract contract, String nodeKey) {
        if (contract == null || contract.getFrozenNodeAssignees() == null || nodeKey == null) {
            return Collections.emptyList();
        }
        List<Long> frozen = contract.getFrozenNodeAssignees().get(nodeKey);
        return frozen == null ? Collections.emptyList() : frozen;
    }

    public boolean isNodeFrozen(GovernanceContract contract, String nodeKey) {
        return !getFrozenAssignees(contract, nodeKey).isEmpty();
    }

    public boolean isExcluded(GovernanceContract contract, Long userId) {
        if (contract == null || contract.getExcludedUserIds() == null || userId == null) {
            return false;
        }
        return contract.getExcludedUserIds().contains(userId);
    }

    public void assertNotExcluded(GovernanceContract contract, Long userId, String actionDesc) {
        if (isExcluded(contract, userId)) {
            throw WorkflowException.permissionDenied("用户 " + userId + " 属于本流程声明回避人员，禁止执行" + actionDesc);
        }
    }

    public void assertAgentAllowed(GovernanceContract contract) {
        if (contract != null && Boolean.TRUE.equals(contract.getForbidAgentApproval())) {
            throw WorkflowException.agentForbidden("本流程已启用严控治理策略，禁止代理审批");
        }
    }

    public List<Long> filterExcluded(GovernanceContract contract, Collection<Long> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> result = new LinkedHashSet<>();
        for (Long uid : candidates) {
            if (uid != null && !isExcluded(contract, uid)) {
                result.add(uid);
            }
        }
        return new ArrayList<>(result);
    }
}
