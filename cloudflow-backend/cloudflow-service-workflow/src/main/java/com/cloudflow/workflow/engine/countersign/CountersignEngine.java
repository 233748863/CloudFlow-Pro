package com.cloudflow.workflow.engine.countersign;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.MemberWeight;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.WeightConfig;
import com.cloudflow.workflow.domain.entity.WfCountersignGroup;
import com.cloudflow.workflow.domain.entity.WfCountersignVote;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.enums.SignMode;
import com.cloudflow.workflow.domain.enums.TaskStatus;
import com.cloudflow.workflow.mapper.WfCountersignGroupMapper;
import com.cloudflow.workflow.mapper.WfCountersignVoteMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 统一会签 / 或签 / 比例签 / 顺序签 / 权重票签决裁引擎。
 */
@Component
@RequiredArgsConstructor
public class CountersignEngine {

    private final WfCountersignGroupMapper groupMapper;
    private final WfCountersignVoteMapper voteMapper;
    private final WfTaskMapper taskMapper;
    private final WorkflowDirectoryService directoryService;
    private final ObjectMapper objectMapper;

    public WfCountersignGroup createGroup(WfInstance instance, NodeDef node, SignMode signMode, List<Long> assignees) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        Map<Long, BigDecimal> weightMap = resolveWeights(instance.getTenantId(), assignees, cfg.getWeightConfig());
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (Long uid : assignees) {
            totalWeight = totalWeight.add(weightMap.getOrDefault(uid, BigDecimal.ONE));
        }

        WfCountersignGroup group = new WfCountersignGroup();
        group.setGroupId("csg_" + UUID.randomUUID().toString().replace("-", ""));
        group.setTenantId(instance.getTenantId());
        group.setInstanceId(instance.getInstanceId());
        group.setNodeKey(node.getId());
        group.setNodeName(node.getTitle());
        group.setSignMode(signMode.name());
        group.setPassPercent(cfg.getPassPercent() != null ? cfg.getPassPercent() : 100);
        group.setTotalCount(assignees.size());
        group.setVotedCount(0);
        group.setApproveCount(0);
        group.setRejectCount(0);
        group.setTotalWeight(totalWeight);
        group.setApproveWeight(BigDecimal.ZERO);
        group.setRejectWeight(BigDecimal.ZERO);
        BigDecimal passWeight = (cfg.getWeightConfig() != null && cfg.getWeightConfig().getPassWeight() != null)
                ? cfg.getWeightConfig().getPassWeight()
                : totalWeight;
        group.setPassWeight(passWeight);
        group.setCurrentIndex(signMode == SignMode.SEQUENTIAL ? 0 : null);
        group.setStatus("VOTING");
        group.setCreateTime(LocalDateTime.now());
        try {
            group.setAssigneeOrderJson(objectMapper.writeValueAsString(assignees));
        } catch (Exception ignored) {
        }
        groupMapper.insert(group);

        for (Long uid : assignees) {
            WfCountersignVote vote = new WfCountersignVote();
            vote.setVoteId("csv_" + UUID.randomUUID().toString().replace("-", ""));
            vote.setTenantId(instance.getTenantId());
            vote.setGroupId(group.getGroupId());
            vote.setVoterId(uid);
            vote.setVoterName(directoryService.getUserDisplayName(instance.getTenantId(), uid));
            vote.setVoteResult("PENDING");
            vote.setVoteWeight(weightMap.getOrDefault(uid, BigDecimal.ONE));
            voteMapper.insert(vote);
        }
        return group;
    }

    /**
     * 记录单个会签成员表决并裁决本组结果（VOTING / PASSED / REJECTED）。
     */
    public VoteOutcome recordVote(WfTask task, boolean approved, String comment) {
        WfCountersignGroup group = groupMapper.selectByTenantAndId(task.getTenantId(), task.getCountersignGroupId());
        if (group == null || !"VOTING".equals(group.getStatus())) {
            return new VoteOutcome("PASSED", null);
        }
        WfCountersignVote vote = voteMapper.selectByGroupAndVoter(group.getGroupId(), task.getAssigneeId());
        BigDecimal weight = BigDecimal.ONE;
        if (vote != null) {
            weight = vote.getVoteWeight() != null ? vote.getVoteWeight() : BigDecimal.ONE;
            vote.setTaskId(task.getTaskId());
            vote.setVoteResult(approved ? "APPROVE" : "REJECT");
            vote.setComment(comment);
            vote.setVoteTime(LocalDateTime.now());
            voteMapper.updateById(vote);
        }

        group.setVotedCount(group.getVotedCount() + 1);
        if (approved) {
            group.setApproveCount(group.getApproveCount() + 1);
            group.setApproveWeight(group.getApproveWeight().add(weight));
        } else {
            group.setRejectCount(group.getRejectCount() + 1);
            group.setRejectWeight(group.getRejectWeight().add(weight));
        }

        SignMode mode = SignMode.parseOrDefault(group.getSignMode(), SignMode.ALL);
        String outcome = evaluateGroupStatus(group, mode);
        Long nextSequentialAssignee = null;

        if ("VOTING".equals(outcome) && mode == SignMode.SEQUENTIAL && approved) {
            List<Long> order = parseOrder(group.getAssigneeOrderJson());
            int nextIdx = (group.getCurrentIndex() == null ? 0 : group.getCurrentIndex()) + 1;
            if (nextIdx < order.size()) {
                group.setCurrentIndex(nextIdx);
                nextSequentialAssignee = order.get(nextIdx);
            } else {
                outcome = "PASSED";
            }
        }

        if (!"VOTING".equals(outcome)) {
            group.setStatus(outcome);
            group.setCompleteTime(LocalDateTime.now());
            cancelRemainingTasks(group.getTenantId(), group.getGroupId(), task.getTaskId());
        }
        groupMapper.updateById(group);
        return new VoteOutcome(outcome, nextSequentialAssignee);
    }

    /**
     * 减签后同步扣减会签总人数与总权重，避免 ALL/PERCENT/WEIGHT 会签永久死锁，并即时重算裁决结果。
     */
    public VoteOutcome removeVoters(Long tenantId, String groupId, java.util.Collection<Long> removedUserIds) {
        if (groupId == null || groupId.isBlank() || removedUserIds == null || removedUserIds.isEmpty()) {
            return new VoteOutcome("VOTING", null);
        }
        WfCountersignGroup group = groupMapper.selectByTenantAndId(tenantId, groupId);
        if (group == null || !"VOTING".equals(group.getStatus())) {
            return new VoteOutcome(group != null ? group.getStatus() : "PASSED", null);
        }
        int removedCount = 0;
        BigDecimal removedWeight = BigDecimal.ZERO;
        for (Long uid : removedUserIds) {
            if (uid == null) {
                continue;
            }
            WfCountersignVote vote = voteMapper.selectByGroupAndVoter(groupId, uid);
            if (vote != null && "PENDING".equals(vote.getVoteResult())) {
                vote.setVoteResult("CANCELLED");
                vote.setVoteTime(LocalDateTime.now());
                voteMapper.updateById(vote);
                removedCount++;
                removedWeight = removedWeight.add(vote.getVoteWeight() != null ? vote.getVoteWeight() : BigDecimal.ONE);
            }
        }
        if (removedCount == 0) {
            return new VoteOutcome(group.getStatus(), null);
        }
        int nextTotal = Math.max(1, group.getTotalCount() - removedCount);
        BigDecimal nextTotalWeight = group.getTotalWeight().subtract(removedWeight).max(BigDecimal.ONE);
        group.setTotalCount(nextTotal);
        group.setTotalWeight(nextTotalWeight);
        if (group.getPassWeight() != null && group.getPassWeight().compareTo(nextTotalWeight) > 0) {
            group.setPassWeight(nextTotalWeight);
        }
        SignMode mode = SignMode.parseOrDefault(group.getSignMode(), SignMode.ALL);
        String outcome = evaluateGroupStatus(group, mode);
        if (!"VOTING".equals(outcome)) {
            group.setStatus(outcome);
            group.setCompleteTime(LocalDateTime.now());
            cancelRemainingTasks(group.getTenantId(), group.getGroupId(), "");
        }
        groupMapper.updateById(group);
        return new VoteOutcome(outcome, null);
    }

    private String evaluateGroupStatus(WfCountersignGroup g, SignMode mode) {
        int total = Math.max(1, g.getTotalCount());
        return switch (mode) {
            case ANY -> {
                if (g.getApproveCount() > 0) {
                    yield "PASSED";
                }
                yield g.getVotedCount() >= total ? "REJECTED" : "VOTING";
            }
            case ALL, SEQUENTIAL -> {
                if (g.getRejectCount() > 0) {
                    yield "REJECTED";
                }
                yield g.getApproveCount() >= total ? "PASSED" : "VOTING";
            }
            case PERCENT -> {
                int targetPct = g.getPassPercent() != null ? g.getPassPercent() : 100;
                double approvePct = (g.getApproveCount() * 100.0) / total;
                if (approvePct >= targetPct) {
                    yield "PASSED";
                }
                double maxPossiblePct = ((total - g.getRejectCount()) * 100.0) / total;
                yield maxPossiblePct < targetPct ? "REJECTED" : "VOTING";
            }
            case WEIGHT -> {
                BigDecimal passWeight = g.getPassWeight() != null ? g.getPassWeight() : g.getTotalWeight();
                if (g.getApproveWeight().compareTo(passWeight) >= 0) {
                    yield "PASSED";
                }
                BigDecimal remaining = g.getTotalWeight().subtract(g.getRejectWeight());
                yield remaining.compareTo(passWeight) < 0 ? "REJECTED" : "VOTING";
            }
            default -> g.getApproveCount() > 0 ? "PASSED" : "REJECTED";
        };
    }

    private void cancelRemainingTasks(Long tenantId, String groupId, String currentTaskId) {
        List<WfTask> todos = taskMapper.selectTodoByCountersignGroup(tenantId, groupId);
        LocalDateTime now = LocalDateTime.now();
        for (WfTask todo : todos) {
            if (!todo.getTaskId().equals(currentTaskId)) {
                todo.setStatus(TaskStatus.CANCELLED.name());
                todo.setCompleteTime(now);
                taskMapper.updateById(todo);
            }
        }
    }

    private Map<Long, BigDecimal> resolveWeights(Long tenantId, List<Long> assignees, WeightConfig cfg) {
        Map<Long, BigDecimal> map = new HashMap<>();
        if (cfg != null && "HR_JOB_LEVEL".equalsIgnoreCase(cfg.getMode())) {
            map.putAll(directoryService.getUserJobLevelWeights(tenantId, assignees));
        }
        if (cfg != null && cfg.getCustomWeights() != null) {
            for (MemberWeight mw : cfg.getCustomWeights()) {
                if (mw.getUserId() != null && mw.getWeight() != null) {
                    map.put(mw.getUserId(), mw.getWeight());
                }
            }
        }
        for (Long uid : assignees) {
            map.putIfAbsent(uid, BigDecimal.ONE);
        }
        return map;
    }

    private List<Long> parseOrder(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }

    public record VoteOutcome(String groupStatus, Long nextSequentialAssigneeId) {
    }
}
