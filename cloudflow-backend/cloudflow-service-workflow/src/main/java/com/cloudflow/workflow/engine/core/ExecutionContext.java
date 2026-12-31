package com.cloudflow.workflow.engine.core;

import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 流程推进单次执行上下文。
 */
@Data
public class ExecutionContext {

    private WfInstance instance;
    private CompiledGraph graph;
    private GovernanceContract governance;
    private Map<String, Object> formData = new LinkedHashMap<>();
    private Map<String, Object> businessVars = new LinkedHashMap<>();
    private Map<String, Object> engineState = new LinkedHashMap<>();
    private Map<String, List<Long>> initiatorSelected = new LinkedHashMap<>();
    private Long operatorId;
    private String operatorName;
    private String comment;
    private int depth;
    private List<Long> wsNotifyUsers = new ArrayList<>();

    public Map<String, Object> mergedVariables() {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (formData != null) {
            merged.putAll(formData);
        }
        // 不可变业务变量优先级高于表单数据，禁止被覆盖
        if (businessVars != null) {
            merged.putAll(businessVars);
        }
        if (governance != null && governance.getImmutableVariables() != null) {
            merged.putAll(governance.getImmutableVariables());
        }
        merged.put("form", formData != null ? formData : Map.of());
        Map<String, Object> processMeta = new LinkedHashMap<>();
        if (instance != null) {
            processMeta.put("instanceId", instance.getInstanceId());
            processMeta.put("processNo", instance.getProcessNo());
            processMeta.put("processKey", instance.getProcessKey());
            processMeta.put("processName", instance.getProcessName());
            processMeta.put("title", instance.getTitle());
        }
        merged.put("process", processMeta);
        Map<String, Object> starterMeta = new LinkedHashMap<>();
        if (instance != null) {
            starterMeta.put("id", instance.getStartUserId());
            starterMeta.put("name", instance.getStartUserName());
            starterMeta.put("deptId", instance.getStartDeptId());
        }
        merged.put("starter", starterMeta);
        return merged;
    }
}
