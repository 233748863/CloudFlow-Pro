package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 驾驶舱聚合总览 VO（单 SQL 聚合，严禁 N+1 循环）。
 */
@Data
public class CrmDashboardOverviewVO {
    private long totalCustomers;
    private long poolCustomers;
    private long activeLeads;
    private long openOpportunities;
    private BigDecimal pipelineAmount = BigDecimal.ZERO;
    private BigDecimal wonAmountThisMonth = BigDecimal.ZERO;
    private BigDecimal pendingReceivableAmount = BigDecimal.ZERO;
    private BigDecimal overdueReceivableAmount = BigDecimal.ZERO;
    private BigDecimal receivedAmountThisMonth = BigDecimal.ZERO;
    private long openTicketCount;
    private long overdueTicketCount;
    private long expiringRenewalCount;
    private List<StageSummaryVO> funnel = new ArrayList<>();
    private List<CrmReceivableAgingBucketVO> agingBuckets = new ArrayList<>();
    private List<CrmWorkspaceTodoItemVO> todos = new ArrayList<>();
    private List<CrmWorkspaceRiskItemVO> risks = new ArrayList<>();
    private List<String> degradedModules = new ArrayList<>();

    @Data
    public static class StageSummaryVO {
        private String stage;
        private String stageLabel;
        private long count;
        private BigDecimal totalAmount = BigDecimal.ZERO;
        private BigDecimal weightedAmount = BigDecimal.ZERO;
    }

    @Data
    public static class KpiMetricsVO {
        private long totalCustomers;
        private long poolCustomers;
        private long activeLeads;
        private long openOpportunities;
        private BigDecimal pipelineAmount;
        private BigDecimal wonAmountThisMonth;
        private BigDecimal pendingReceivableAmount;
        private BigDecimal overdueReceivableAmount;
        private BigDecimal receivedAmountThisMonth;
        private long openTicketCount;
        private long overdueTicketCount;
        private long expiringRenewalCount;
    }
}
