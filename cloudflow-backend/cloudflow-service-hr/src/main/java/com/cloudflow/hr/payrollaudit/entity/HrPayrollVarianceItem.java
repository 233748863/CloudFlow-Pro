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
 * HR 发薪前逐人差异审计与确定性归因明细表实体。
 */
@Data
@TableName("hr_payroll_variance_item")
public class HrPayrollVarianceItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "item_id", type = IdType.AUTO)
    private Long itemId;

    private Long tenantId;

    private Long auditId;

    private Long batchId;

    private Long employeeId;

    private String employeeName;

    private String deptName;

    private Long salarySlipId;

    private Long prevSalarySlipId;

    private String changeCategory;

    private String severity;

    private String reasonSummary;

    private BigDecimal prevGross;

    private BigDecimal currGross;

    private BigDecimal prevTax;

    private BigDecimal currTax;

    private BigDecimal prevNet;

    private BigDecimal currNet;

    private BigDecimal netDelta;

    private BigDecimal netDeltaPct;

    private String attributionJson;

    private Integer confirmedFlag;

    private String confirmRemark;

    private String confirmedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmedTime;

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
