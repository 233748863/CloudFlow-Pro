package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程引擎健康检查视图（强类型 VO）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowHealthVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String status;
    private Long timestamp;
    private ComponentHealthVO database;
    private ComponentHealthVO redis;
    private ComponentHealthVO distributedLock;
    private EngineHealthVO engine;
    private Long zombieInstances;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComponentHealthVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String status;
        private Long instanceCount;
        private String error;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EngineHealthVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String status;
        private Long runningInstances;
        private Long pendingTasks;
        private String error;
    }
}
