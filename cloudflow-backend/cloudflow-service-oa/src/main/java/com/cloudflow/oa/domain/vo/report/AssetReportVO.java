package com.cloudflow.oa.domain.vo.report;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 固定资产经营统计报表视图对象。
 */
@Data
public class AssetReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<TotalRow> summary;
    private List<DistributionRow> distribution;
    private List<DepreciationRow> depreciation;
    private List<RepairRow> repairs;

    @Data
    public static class TotalRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long assetCount;
        private BigDecimal purchaseAmount;
        private BigDecimal accumulatedDepreciation;
        private BigDecimal netBookValue;
    }

    @Data
    public static class DistributionRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private String dimension;
        private String groupName;
        private Long assetCount;
        private BigDecimal purchaseAmount;
        private BigDecimal netBookValue;
    }

    @Data
    public static class DepreciationRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private String period;
        private String categoryName;
        private BigDecimal depreciationAmount;
        private Long assetCount;
    }

    @Data
    public static class RepairRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long assetId;
        private String assetName;
        private Long repairCount;
        private BigDecimal repairCost;
        private BigDecimal downtimeHours;
        private BigDecimal capitalizedAmount;
    }
}
