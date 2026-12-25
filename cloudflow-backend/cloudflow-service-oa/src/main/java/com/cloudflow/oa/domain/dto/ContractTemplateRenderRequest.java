package com.cloudflow.oa.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 合同模板渲染变量请求对象（兼容直接平铺变量 JSON 与嵌套 variables 字段）。
 */
public class ContractTemplateRenderRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Map<String, Object> variables = new LinkedHashMap<>();

    @JsonAnySetter
    public void putVariable(String key, Object value) {
        if ("variables".equals(key) && value instanceof Map<?, ?> nested) {
            for (Map.Entry<?, ?> entry : nested.entrySet()) {
                if (entry.getKey() != null) {
                    this.variables.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
            return;
        }
        this.variables.put(key, value);
    }

    public Map<String, Object> toVariablesMap() {
        return this.variables;
    }
}
