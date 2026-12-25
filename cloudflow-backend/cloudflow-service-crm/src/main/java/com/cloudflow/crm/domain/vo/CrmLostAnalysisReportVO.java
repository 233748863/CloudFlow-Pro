package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class CrmLostAnalysisReportVO {
    private long totalCount;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private List<ReasonItemVO> reasons = new ArrayList<>();
    private List<ReasonItemVO> byReason = new ArrayList<>();
    private List<CompetitorItemVO> competitors = new ArrayList<>();
    private List<CompetitorItemVO> byCompetitor = new ArrayList<>();
    private List<TrendItemVO> trend = new ArrayList<>();

    @Data
    public static class ReasonItemVO {
        private Long reasonId;
        private String reasonName;
        private long count;
        private BigDecimal amount;
        private BigDecimal ratio;
    }

    @Data
    public static class CompetitorItemVO {
        private Long competitorId;
        private String competitorName;
        private long wonCount;
        private long lostCount;
        private long count;
        private BigDecimal amount;
    }

    @Data
    public static class TrendItemVO {
        private String month;
        private long count;
        private BigDecimal amount;
    }
}
