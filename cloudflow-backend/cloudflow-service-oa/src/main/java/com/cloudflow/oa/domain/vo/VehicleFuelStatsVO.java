package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;

/**
 * 车辆油耗统计视图对象
 */
@Data
public class VehicleFuelStatsVO {

    private Integer count = 0;
    private BigDecimal totalLiters = BigDecimal.ZERO;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal avgFuelPer100km = BigDecimal.ZERO;
    private Map<String, BigDecimal> monthlyAmount = new TreeMap<>();
    private Map<String, BigDecimal> monthlyFuelPer100km = new TreeMap<>();
}
