package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class HrAttendanceRulePayload {

    private Long id;

    private Long tenantId;
    private String ruleCode;
    private String ruleName;
    private String ruleType;
    private Long shiftId;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    @JsonIgnore
    private JsonNode checkMethodsJson;

    private JsonNode configJson;

    public List<String> getCheckMethods() {
        if (checkMethodsJson == null || !checkMethodsJson.isArray()) return null;
        List<String> methods = new ArrayList<>();
        for (JsonNode method : checkMethodsJson) {
            if (!method.isTextual()) return null;
            methods.add(method.textValue());
        }
        return methods;
    }

    public void setCheckMethods(List<String> methods) {
        if (methods == null) { checkMethodsJson = null; return; }
        ArrayNode values = JsonNodeFactory.instance.arrayNode();
        methods.forEach(values::add);
        checkMethodsJson = values;
    }

    public boolean hasValidCheckMethods() {
        if (checkMethodsJson == null || checkMethodsJson.isNull()) return true;
        if (!checkMethodsJson.isArray()) return false;
        for (JsonNode method : checkMethodsJson) {
            if (!method.isTextual() || !List.of("APP", "WEB", "FACE", "CARD", "WIFI", "GPS").contains(method.textValue())) return false;
        }
        return true;
    }
}
