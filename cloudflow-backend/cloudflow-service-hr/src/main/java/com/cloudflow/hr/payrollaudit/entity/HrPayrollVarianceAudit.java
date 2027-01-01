package com.cloudflow.hr.payrollaudit.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * HR 发薪前环比差异审计门禁主表实体。
 */
@Data
@TableName("hr_payroll_variance_audit")
public class HrPayrollVarianceAudit implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "audit_id", type = IdType.AUTO)
    private Long auditId;

    private Long tenantId;

    private Long batchId;

    private Long baselineBatchId;

    private BigDecimal warnPctThreshold;

    private BigDecimal warnAbsThreshold;

    private Integer blockerCount;

    private Integer warningCount;

    private Integer confirmedWarningCount;

    private Integer infoCount;

    private BigDecimal prevTotalGross;

    private BigDecimal currTotalGross;

    private BigDecimal totalGrossDelta;

    private BigDecimal prevTotalNet;

    private BigDecimal currTotalNet;

    private BigDecimal totalNetDelta;

    private String auditStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditedTime;

    @TableField(fill = FieldFill.INSERT)
    private Integer deleted;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
