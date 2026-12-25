package ${entityPackage};

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
<#if (table.versionFieldFlag!0) == 1>
import com.baomidou.mybatisplus.annotation.Version;
</#if>
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
<#if hasBigDecimal>
import java.math.BigDecimal;
</#if>
<#if hasLocalDate>
import java.time.LocalDate;
</#if>
<#if hasLocalDateTime>
import java.time.LocalDateTime;
</#if>
<#if hasLocalTime>
import java.time.LocalTime;
</#if>
<#if hasCollectionFields>
import java.util.List;
</#if>

/**
 * ${table.javaDocFunctionName}
 *
 * @author ${table.javaDocAuthor}
 */
@Data
@TableName("${table.tableName}")
public class ${ClassName} implements Serializable {
    private static final long serialVersionUID = 1L;

<#if (pkColumn.incrementFlag!0) == 1>
<#if pkColumn.columnMappingRequired>
    @TableId(value = "${pkColumn.columnName}", type = IdType.AUTO)
<#else>
    @TableId(type = IdType.AUTO)
</#if>
<#else>
<#if pkColumn.columnMappingRequired>
    @TableId("${pkColumn.columnName}")
<#else>
    @TableId
</#if>
</#if>
    private ${pkColumn.javaType} ${pkColumn.javaField};

<#if (table.tenantFieldFlag!0) == 1>
    private Long tenantId;

</#if>
<#list businessColumns as column>
    /** ${column.javaDocColumnComment} */
<#if column.columnMappingRequired>
    @TableField("${column.columnName}")
</#if>
<#if column.javaType == 'LocalDateTime'>
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
<#elseif column.javaType == 'LocalDate'>
    @JsonFormat(pattern = "yyyy-MM-dd")
<#elseif column.javaType == 'LocalTime'>
    @JsonFormat(pattern = "HH:mm:ss")
</#if>
    private ${column.javaType} ${column.javaField};

</#list>
<#list betweenColumns as column>
    /** ${column.javaDocColumnComment}查询起始值。 */
    @TableField(exist = false)
    private ${column.javaType} begin${column.capJavaField};

    /** ${column.javaDocColumnComment}查询结束值。 */
    @TableField(exist = false)
    private ${column.javaType} end${column.capJavaField};

</#list>
<#list inColumns as column>
    /** ${column.javaDocColumnComment}批量查询值。 */
    @TableField(exist = false)
    private List<${column.javaType}> ${column.javaField}List;

</#list>
<#if treeTemplate>
    /** 子节点，仅用于树形接口返回。 */
    @TableField(exist = false)
    private List<${ClassName}> children = new java.util.ArrayList<>();

</#if>
<#if (table.logicDeleteFlag!0) == 1>
    @TableField(fill = FieldFill.INSERT)
    private Integer deleted;

</#if>
<#if (table.versionFieldFlag!0) == 1>
    @Version
    private Integer version;

</#if>
<#if hasCreateBy>
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

</#if>
<#if hasCreateTime>
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(fill = FieldFill.INSERT)
    private java.time.LocalDateTime createTime;

</#if>
<#if hasUpdateBy>
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

</#if>
<#if hasUpdateTime>
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private java.time.LocalDateTime updateTime;
</#if>
}
