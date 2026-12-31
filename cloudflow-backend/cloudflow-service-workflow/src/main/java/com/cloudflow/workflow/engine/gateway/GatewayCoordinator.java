package com.cloudflow.workflow.engine.gateway;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.entity.WfGatewayActivation;
import com.cloudflow.workflow.domain.entity.WfGatewayBranchArrival;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.mapper.WfGatewayActivationMapper;
import com.cloudflow.workflow.mapper.WfGatewayBranchArrivalMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 并行网关与包容网关分流激活与多入边自由汇聚协调器。
 */
@Component
@RequiredArgsConstructor
public class GatewayCoordinator {

    private final WfGatewayActivationMapper activationMapper;
    private final WfGatewayBranchArrivalMapper arrivalMapper;
    private final ObjectMapper objectMapper;

    /**
     * 网关分流时登记激活轮次，并自动识别下游汇聚节点。
     */
    public WfGatewayActivation registerFork(Long tenantId, String instanceId, String gatewayId,
                                            String joinType, List<EdgeDef> activatedEdges, CompiledGraph graph) {
        String joinNodeKey = findCommonJoinNode(gatewayId, activatedEdges, graph);
        if (joinNodeKey == null || activatedEdges.size() <= 1) {
            return null;
        }
        List<String> branchKeys = new ArrayList<>();
        for (EdgeDef edge : activatedEdges) {
            branchKeys.add(edge.getId() != null ? edge.getId() : (edge.getSource() + "->" + edge.getTarget()));
        }
        WfGatewayActivation act = new WfGatewayActivation();
        act.setActivationId("gwa_" + UUID.randomUUID().toString().replace("-", ""));
        act.setTenantId(tenantId);
        act.setInstanceId(instanceId);
        act.setGatewayId(gatewayId);
        act.setJoinNodeKey(joinNodeKey);
        act.setJoinType(joinType);
        act.setExpectedCount(activatedEdges.size());
        act.setStatus("WAITING");
        act.setCreateTime(LocalDateTime.now());
        act.setUpdateTime(LocalDateTime.now());
        try {
            act.setActivatedBranchesJson(objectMapper.writeValueAsString(branchKeys));
        } catch (Exception ignored) {
            act.setActivatedBranchesJson("[]");
        }
        activationMapper.insert(act);
        return act;
    }

    /**
     * 当分支到达汇聚点时登记防重到达记录；返回 true 表示汇聚条件已满足可以放行。
     */
    public boolean arriveAndCheckRelease(Long tenantId, String instanceId, String joinNodeKey,
                                         String incomingBranchKey, String joinStrategy) {
        WfGatewayActivation act = activationMapper.selectWaitingByInstanceAndJoin(tenantId, instanceId, joinNodeKey);
        if (act == null) {
            return true;
        }
        WfGatewayBranchArrival arrival = new WfGatewayBranchArrival();
        arrival.setTenantId(tenantId);
        arrival.setInstanceId(instanceId);
        arrival.setGatewayId(act.getGatewayId());
        arrival.setActivationId(act.getActivationId());
        arrival.setBranchKey(incomingBranchKey != null ? incomingBranchKey : ("br_" + System.nanoTime()));
        arrival.setArrivedAt(LocalDateTime.now());
        arrivalMapper.insertIgnore(arrival);

        int arrivedCount = arrivalMapper.countByActivation(tenantId, act.getActivationId());
        boolean release = "ANY".equalsIgnoreCase(joinStrategy)
                ? arrivedCount >= 1
                : arrivedCount >= act.getExpectedCount();
        if (release) {
            act.setStatus("RELEASED");
            act.setReleasedAt(LocalDateTime.now());
            act.setUpdateTime(LocalDateTime.now());
            activationMapper.updateById(act);
        }
        return release;
    }

    private String findCommonJoinNode(String gatewayId, List<EdgeDef> branches, CompiledGraph graph) {
        if (branches == null || branches.size() < 2) {
            return null;
        }
        List<Set<String>> reachableSets = new ArrayList<>();
        for (EdgeDef edge : branches) {
            Set<String> visited = new HashSet<>();
            Deque<String> queue = new ArrayDeque<>();
            queue.add(edge.getTarget());
            visited.add(edge.getTarget());
            while (!queue.isEmpty()) {
                String curr = queue.poll();
                for (EdgeDef next : graph.outgoingEdges(curr)) {
                    if (visited.add(next.getTarget())) {
                        queue.add(next.getTarget());
                    }
                }
            }
            reachableSets.add(visited);
        }
        // 取所有分支都可达的最近汇聚节点（广度优先遍历第一条分支找到首个交集节点）
        Deque<String> bfs = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        bfs.add(branches.get(0).getTarget());
        seen.add(branches.get(0).getTarget());
        while (!bfs.isEmpty()) {
            String candidate = bfs.poll();
            if (!candidate.equals(gatewayId) && graph.incomingEdges(candidate).size() >= 2) {
                boolean allReach = true;
                for (Set<String> set : reachableSets) {
                    if (!set.contains(candidate)) {
                        allReach = false;
                        break;
                    }
                }
                if (allReach) {
                    return candidate;
                }
            }
            for (EdgeDef next : graph.outgoingEdges(candidate)) {
                if (seen.add(next.getTarget())) {
                    bfs.add(next.getTarget());
                }
            }
        }
        return null;
    }
}
