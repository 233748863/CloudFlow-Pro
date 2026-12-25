package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysCodegenTableVO {
    private Long tableId;
    private String tableName;
    private String tableComment;
    private String moduleName;
    private String businessName;
    private String className;
    private String functionName;
    private String packageName;
    private String author;
    private String tplCategory;
    private Long parentMenuId;
    private String subTableName;
    private String subTableFk;
    private String treeParentCode;
    private String treeNameCode;
    private Integer tenantFieldFlag;
    private Integer logicDeleteFlag;
    private Integer versionFieldFlag;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
