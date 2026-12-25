package com.cloudflow.oa.domain.vo.report;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 供应商经营统计报表视图对象。
 */
@Data
public class SupplierReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<StandingRow> standing;
    private List<ScoreRow> scores;
    private List<ExpiryRow> expiry;
    private List<PurchaseRow> purchases;

    @Data
    public static class StandingRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private String standing;
        private String indicatorColor;
        private Long supplierCount;
    }

    @Data
    public static class ScoreRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long supplierId;
        private String supplierName;
        private String periodType;
        private LocalDate periodStart;
        private LocalDate periodEnd;
        private BigDecimal totalScore;
        private String standing;
    }

    @Data
    public static class ExpiryRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long qualificationId;
        private Long supplierId;
        private String supplierName;
        private String certName;
        private LocalDate expireDate;
        private String verifyStatus;
        private Integer remainingDays;
    }

    @Data
    public static class PurchaseRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long supplierId;
        private String supplierName;
        private BigDecimal score;
        private String standing;
        private BigDecimal purchaseAmount;
        private Long purchaseCount;
    }
}
