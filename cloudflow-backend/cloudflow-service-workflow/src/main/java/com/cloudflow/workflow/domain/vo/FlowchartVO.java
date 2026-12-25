package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程图结构与运行时高亮视图（强类型 VO）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowchartVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processKey;
    private String processName;
    private Integer version;
    private String instanceId;
    private String processStatus;
    private List<FlowchartNodeVO> nodes;
    private List<FlowchartEdgeVO> edges;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FlowchartNodeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String type;
        private String label;
        private String status;
        private Integer x;
        private Integer y;
        private String icon;
        private String approverType;
        private String approverValue;
        private String condition;
        private String signType;
        private String joinNodeKey;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FlowchartEdgeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String source;
        private String target;
        private String label;
        private String status;
        private Boolean isDefault;
    }
}
