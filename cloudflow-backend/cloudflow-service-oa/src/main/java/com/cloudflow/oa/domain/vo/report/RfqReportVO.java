package com.cloudflow.oa.domain.vo.report;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 询价比价合规报表视图对象。
 */
@Data
public class RfqReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<SummaryRow> summary;
    private List<SavingsRow> savings;
    private List<ResponseRow> responses;
    private List<NonLowestRow> nonLowest;

    @Data
    public static class SummaryRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long rfqCount;
        private BigDecimal averageInvited;
        private BigDecimal averageResponseRate;
        private Long awardedCount;
    }

    @Data
    public static class SavingsRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private String currency;
        private Long awardedCount;
        private BigDecimal averageSavings;
        private BigDecimal totalSavings;
    }

    @Data
    public static class ResponseRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long supplierId;
        private String supplierName;
        private Long invitedCount;
        private Long respondedCount;
        private BigDecimal responseRate;
    }

    @Data
    public static class NonLowestRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long rfqId;
        private String rfqNo;
        private String title;
        private String supplierName;
        private String currency;
        private BigDecimal awardedAmount;
        private BigDecimal lowestAmount;
        private String awardReason;
        private LocalDateTime awardTime;
    }
}
