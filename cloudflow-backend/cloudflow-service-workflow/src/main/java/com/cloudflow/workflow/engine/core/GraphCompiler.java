package com.cloudflow.workflow.engine.core;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.exception.WorkflowException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * WorkflowGraphDSL v2 编译器：将 JSON 解析为 O(1) 邻接索引与标准 SHA-256 摘要。
 */
@Component
@RequiredArgsConstructor
public class GraphCompiler {

    private final ObjectMapper objectMapper;

    public CompiledGraph compile(String graphJson) {
        if (graphJson == null || graphJson.isBlank()) {
            throw WorkflowException.validationError("流程模型定义不能为空");
        }
        try {
            WorkflowGraphDsl dsl = objectMapper.readValue(graphJson, WorkflowGraphDsl.class);
            return compile(dsl);
        } catch (WorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            throw WorkflowException.validationError("流程 DSL 解析失败: " + ex.getMessage());
        }
    }

    public CompiledGraph compile(WorkflowGraphDsl dsl) {
        if (dsl == null || dsl.getNodes() == null || dsl.getNodes().isEmpty()) {
            throw WorkflowException.validationError("流程模型至少包含开始与结束节点");
        }
        Map<String, NodeDef> nodeMap = new LinkedHashMap<>();
        Map<String, List<EdgeDef>> outgoing = new LinkedHashMap<>();
        Map<String, List<EdgeDef>> incoming = new LinkedHashMap<>();
        NodeDef startNode = null;
        List<NodeDef> endNodes = new ArrayList<>();

        for (NodeDef node : dsl.getNodes()) {
            if (node == null || node.getId() == null || node.getId().isBlank()) {
                continue;
            }
            nodeMap.put(node.getId(), node);
            outgoing.put(node.getId(), new ArrayList<>());
            incoming.put(node.getId(), new ArrayList<>());
            NodeType type = NodeType.parse(node.getType());
            if (type == NodeType.START) {
                startNode = node;
            } else if (type == NodeType.END) {
                endNodes.add(node);
            }
        }
        if (dsl.getEdges() != null) {
            for (EdgeDef edge : dsl.getEdges()) {
                if (edge == null || edge.getSource() == null || edge.getTarget() == null) {
                    continue;
                }
                if (outgoing.containsKey(edge.getSource()) && incoming.containsKey(edge.getTarget())) {
                    outgoing.get(edge.getSource()).add(edge);
                    incoming.get(edge.getTarget()).add(edge);
                }
            }
        }
        Comparator<EdgeDef> priorityOrder = Comparator
                .comparing((EdgeDef e) -> Boolean.TRUE.equals(e.getIsDefault()))
                .thenComparingInt(e -> e.getPriority() != null ? e.getPriority() : 999);
        for (List<EdgeDef> edges : outgoing.values()) {
            edges.sort(priorityOrder);
        }
        return new CompiledGraph(dsl, nodeMap, outgoing, incoming, startNode, endNodes);
    }

    public String computeDigest(Object dslOrString) {
        try {
            String raw = dslOrString instanceof String text
                    ? text
                    : objectMapper.writeValueAsString(dslOrString);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw WorkflowException.invalidState("计算模型摘要失败: " + ex.getMessage());
        }
    }

    @Getter
    public static final class CompiledGraph {
        private final WorkflowGraphDsl dsl;
        private final Map<String, NodeDef> nodeMap;
        private final Map<String, List<EdgeDef>> outgoing;
        private final Map<String, List<EdgeDef>> incoming;
        private final NodeDef startNode;
        private final List<NodeDef> endNodes;

        public CompiledGraph(WorkflowGraphDsl dsl, Map<String, NodeDef> nodeMap,
                             Map<String, List<EdgeDef>> outgoing, Map<String, List<EdgeDef>> incoming,
                             NodeDef startNode, List<NodeDef> endNodes) {
            this.dsl = dsl;
            this.nodeMap = Collections.unmodifiableMap(nodeMap);
            this.outgoing = outgoing;
            this.incoming = incoming;
            this.startNode = startNode;
            this.endNodes = Collections.unmodifiableList(endNodes);
        }

        public NodeDef node(String nodeId) {
            return nodeMap.get(nodeId);
        }

        public List<EdgeDef> outgoingEdges(String nodeId) {
            return outgoing.getOrDefault(nodeId, Collections.emptyList());
        }

        public List<EdgeDef> incomingEdges(String nodeId) {
            return incoming.getOrDefault(nodeId, Collections.emptyList());
        }
    }
}
