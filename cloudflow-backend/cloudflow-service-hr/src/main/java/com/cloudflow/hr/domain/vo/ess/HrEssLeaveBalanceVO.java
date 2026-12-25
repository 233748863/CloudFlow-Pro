package com.cloudflow.hr.domain.vo.ess;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 员工自助假期余额项 VO。
 */
@Data
@Schema(name = "HrEssLeaveBalanceVO", description = "员工自助假期余额项 VO")
public class HrEssLeaveBalanceVO {

    private Long leaveTypeId;
    private Long periodId;
    private String leaveCode;
    private String leaveName;
    private String unit;
    private BigDecimal totalQuota;
    private BigDecimal usedQuota;
    private BigDecimal frozenQuota;
    private BigDecimal availableQuota;
    private LocalDate expiryDate;
}
