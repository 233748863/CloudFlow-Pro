package com.cloudflow.oa.domain.vo.report;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 合同履约经营统计报表视图对象。
 */
@Data
public class ContractReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<DashboardRow> dashboard;
    private List<OverdueRow> overdue;
    private List<RateRow> byType;
    private List<RateRow> byOwner;
    private List<RateRow> byCounterparty;

    @Data
    public static class DashboardRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long contractId;
        private String contractNo;
        private String contractName;
        private String counterpartyName;
        private String ownerName;
        private String status;
        private String fulfilmentStatus;
        private LocalDate fulfilmentDeadline;
        private Integer fulfilledTermCount;
        private Integer totalTermCount;
        private BigDecimal fulfilmentProgress;
    }

    @Data
    public static class OverdueRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long termId;
        private Long contractId;
        private String contractName;
        private String termContent;
        private String responsibleName;
        private LocalDate deadlineDate;
        private Integer overdueDays;
    }

    @Data
    public static class RateRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private String groupKey;
        private String groupName;
        private Long contractCount;
        private Long fulfilledContractCount;
        private Long fulfilledTermCount;
        private Long totalTermCount;
        private BigDecimal fulfilmentRate;
    }
}
