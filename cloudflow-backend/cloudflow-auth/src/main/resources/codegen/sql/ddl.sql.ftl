-- ${table.functionName} 建表骨架（请在评审后执行）
DROP TABLE IF EXISTS ${table.tableName};
CREATE TABLE ${table.tableName} (
<#list ddlColumns as column>
  ${column.columnName} ${column.columnType}<#if (column.incrementFlag!0) == 1> AUTO_INCREMENT</#if><#if (column.requiredFlag!0) == 1> NOT NULL</#if> COMMENT '${column.escapedColumnComment}',
</#list>
<#if (table.tenantFieldFlag!0) == 1>
  tenant_id BIGINT(20) DEFAULT 100000 COMMENT '租户ID',
</#if>
<#if (table.logicDeleteFlag!0) == 1>
  deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除(0=未删除 1=已删除)',
</#if>
<#if (table.versionFieldFlag!0) == 1>
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
</#if>
<#if hasCreateBy>
  create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
</#if>
<#if hasCreateTime>
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
</#if>
<#if hasUpdateBy>
  update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
</#if>
<#if hasUpdateTime>
  update_time DATETIME DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
</#if>
  PRIMARY KEY (${pkColumn.columnName})
<#if (table.tenantFieldFlag!0) == 1>
  ,KEY idx_${table.businessName}_tenant (tenant_id)
</#if>
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COMMENT='${table.escapedFunctionName}';
