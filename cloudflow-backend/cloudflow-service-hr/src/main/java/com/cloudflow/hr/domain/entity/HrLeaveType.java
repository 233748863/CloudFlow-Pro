package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName(value = "hr_leave_type", autoResultMap = true)
public class HrLeaveType implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String leaveCode;

    private String leaveName;

    private Integer needQuota;

    private Integer isPaid;

    private String unit;

    private BigDecimal maxDaysPerYear;

    private Integer applicableAfterDays;

    private BigDecimal maxContinuousDays;

    private Integer carryForwardFlag;

    private BigDecimal maxCarryForwardDays;

    private Integer carryForwardExpireDays;

    private Integer earnedLeaveFlag;

    private String earnedLeaveFrequency;

    private String roundingMode;

    private Integer encashmentFlag;

    private Long encashmentComponentId;

    private Integer lwpFlag;

    private Integer partialPaidFlag;

    private BigDecimal salaryFractionPerDay;

    private Integer compensatoryFlag;

    private Integer optionalLeaveFlag;

    private Integer includeHolidayFlag;

    private Integer allowNegativeFlag;

    private Integer allowOverAllocationFlag;

    private Integer needAttachmentFlag;

    private Integer status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private JsonNode quotaRule;
}
