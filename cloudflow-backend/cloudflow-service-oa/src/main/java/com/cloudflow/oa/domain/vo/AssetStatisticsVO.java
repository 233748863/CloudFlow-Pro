package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 固定资产统计概览视图对象
 */
@Data
public class AssetStatisticsVO {

    private Integer total = 0;
    private Map<String, Long> statusCount = new LinkedHashMap<>();
    private Map<String, Long> categoryCount = new LinkedHashMap<>();
    private BigDecimal totalValue = BigDecimal.ZERO;
    private Map<String, BigDecimal> categoryValue = new LinkedHashMap<>();
    private BigDecimal netBookValue = BigDecimal.ZERO;
    private BigDecimal accumulatedDepreciation = BigDecimal.ZERO;
}
