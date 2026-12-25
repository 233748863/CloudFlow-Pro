package com.cloudflow.workflow.domain.dto;

import java.io.Serializable;
import java.util.Map;
import lombok.Data;

/**
 * 内存实时沙盒仿真请求 DTO（直接基于未保存的画布 modelJson 执行，零写库）。
 */
@Data
public class SimulationPreviewRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private String modelJson;
    private Map<String, Object> variables;
    private boolean simulateAllBranches;
    private int maxDepth = 50;
}
