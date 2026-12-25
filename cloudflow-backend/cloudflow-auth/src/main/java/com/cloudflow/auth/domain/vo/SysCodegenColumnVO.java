package com.cloudflow.auth.domain.vo;

import lombok.Data;

@Data
public class SysCodegenColumnVO {
    private Long columnId;
    private Long tableId;
    private String columnName;
    private String columnComment;
    private String columnType;
    private String javaType;
    private String javaField;
    private Integer pkFlag;
    private Integer incrementFlag;
    private Integer requiredFlag;
    private Integer insertFlag;
    private Integer editFlag;
    private Integer listFlag;
    private Integer queryFlag;
    private String queryType;
    private String htmlType;
    private String dictType;
    private Integer auditFieldFlag;
    private Integer sortNo;
}
