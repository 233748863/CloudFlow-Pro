package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_leave_quota")
public class HrLeaveQuota implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private Long leaveTypeId;

    private Long periodId;

    private BigDecimal totalQuota;

    private BigDecimal usedQuota;

    private BigDecimal frozenQuota;

    private BigDecimal availableQuota;

    private LocalDate expiryDate;

    private LocalDateTime lastCalcTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
