package com.cloudflow.auth.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 系统业务规则。
 */
@Data
@TableName("sys_business_rule")
public class BusinessRule implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private String ruleCode;
    private String ruleName;
    private String module;
    private BigDecimal thresholdValue;
    private String effect;
    private Integer enabled;
    private Integer priority;
    private String remark;

    /**
     * 多条件组合表达式 JSON（持久化于已发布版本的 snapshot_json 中，格式：{"logic":"AND|OR","conditions":[{"field":"...","op":">=","value":"..."}]}）。
     */
    @TableField(exist = false)
    private String conditionExpression;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
