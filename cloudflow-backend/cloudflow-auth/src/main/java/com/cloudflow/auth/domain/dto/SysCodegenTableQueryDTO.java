package com.cloudflow.auth.domain.dto;

import lombok.Data;

@Data
public class SysCodegenTableQueryDTO {
    private String tableName;
    private String functionName;
    private String moduleName;
}
