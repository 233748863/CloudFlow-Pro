package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 车辆费用统计视图对象
 */
@Data
public class VehicleExpenseStatsVO {

    private BigDecimal totalAmount = BigDecimal.ZERO;
    private Long count = 0L;
    private BigDecimal monthlyAmount = BigDecimal.ZERO;
    private BigDecimal lastMonthAmount = BigDecimal.ZERO;
    private Map<String, BigDecimal> byType = new LinkedHashMap<>();
}
