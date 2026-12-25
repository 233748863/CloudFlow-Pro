package com.cloudflow.auth.domain.dto;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 打印模板示例预览入参。
 */
@Data
public class PrintPreviewRequestDTO {
    private Map<String, Object> variables = new LinkedHashMap<>();
}
