package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 车辆统计概览视图对象。
 */
@Data
public class VehicleStatsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int total;
    private long available;
    private long booked;
    private long inUse;
    private long maintenance;
    private long scrapped;
    private long insuranceExpiringSoon;
    private long annualInspectionExpiringSoon;
    private long maintenanceDueSoon;
    private long pendingViolationCount;
    private long overdueRiskCount;
    private BigDecimal expenseAmount30d;
    private long usageCount30d;
}
