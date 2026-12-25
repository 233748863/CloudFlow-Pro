package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.redis.core.SysDictHelper;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.CrmRenewal;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.domain.dto.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.vo.CrmCustomerWorkspaceVO;
import com.cloudflow.crm.domain.vo.CrmRenewalVO;
import com.cloudflow.crm.domain.vo.CrmDashboardOverviewVO;
import com.cloudflow.crm.domain.vo.CrmDashboardSummaryVO;
import com.cloudflow.crm.domain.vo.CrmDashboardWorkplaceVO;
import com.cloudflow.crm.domain.vo.CrmLinkSummaryVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityBoardCardVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityBoardColumnVO;
import com.cloudflow.crm.domain.vo.CrmReceivableAgingBucketVO;
import com.cloudflow.crm.domain.vo.CrmWorkspaceActivityItemVO;
import com.cloudflow.crm.domain.vo.CrmWorkspaceRiskItemVO;
import com.cloudflow.crm.domain.vo.CrmWorkspaceTodoItemVO;
import com.cloudflow.crm.domain.vo.RemoteBudgetLinkVO;
import com.cloudflow.crm.domain.vo.RemoteContractLinkVO;
import com.cloudflow.crm.domain.vo.RemoteInvoiceLinkVO;
import com.cloudflow.crm.domain.vo.RemoteProjectLinkVO;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmContactMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmDashboardMapper;
import com.cloudflow.crm.mapper.CrmOpportunityMapper;
import com.cloudflow.crm.mapper.CrmQuoteMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.mapper.CrmRenewalMapper;
import com.cloudflow.crm.mapper.CrmServiceTicketMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmCustomerWorkspaceService;
import com.cloudflow.crm.service.remote.CrmOaSupportHelper;
import com.cloudflow.crm.service.remote.RemoteOaCrmClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 客户工作台与 CRM 驾驶舱聚合服务（纯只读）。
 * 1) 严禁在 GET 路径写库（健康度走 evaluate 纯内存计算）；
 * 2) 跨模块 OA 预算改为按 projectIds 批量单次查询，远程异常显式写入 degradedModules；
 * 3) 驾驶舱总览采用单 SQL 聚合（CrmDashboardMapper.xml），彻底根除 N+1 循环。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmCustomerWorkspaceServiceImpl implements ICrmCustomerWorkspaceService {

    private final ICrmCustomerService crmCustomerService;
    private final CrmCustomerMapper customerMapper;
    private final CrmContactMapper contactMapper;
    private final CrmActivityMapper activityMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final CrmQuoteMapper quoteMapper;
    private final CrmReceivableMapper receivableMapper;
    private final CrmRenewalMapper renewalMapper;
    private final CrmServiceTicketMapper serviceTicketMapper;
    private final CrmDashboardMapper dashboardMapper;
    private final CrmOaSupportHelper oaSupport;
    private final SysDictHelper sysDictHelper;
    private final CrmLostAnalysisService lostAnalysisService;
    private final CrmCustomerHealthService healthService;

    @Override
    public CrmCustomerWorkspaceVO getWorkspace(Long customerId) {
        return buildWorkspace(crmCustomerService.getAccessibleCustomer(customerId));
    }

    private CrmCustomerWorkspaceVO buildWorkspace(CrmCustomer customer) {
        Long customerId = customer.getCustomerId();
        Long tenantId = customer.getTenantId() != null ? customer.getTenantId() : CrmRecordSupport.tenantId();
        CrmCustomerWorkspaceVO workspace = new CrmCustomerWorkspaceVO();
        List<String> degradedModules = new ArrayList<>();
        workspace.setCustomer(customer);
        workspace.setContacts(contactMapper.selectByCustomerId(tenantId, customerId));
        workspace.setActivities(activityMapper.selectList(new LambdaQueryWrapper<CrmActivity>()
                .eq(CrmActivity::getCustomerId, customerId)
                .eq(CrmActivity::getDeleted, CrmConstants.DelFlag.NORMAL)
                .orderByDesc(CrmActivity::getStartTime)));
        workspace.setOpportunities(opportunityMapper.selectList(new LambdaQueryWrapper<CrmOpportunity>()
                .eq(CrmOpportunity::getCustomerId, customerId)
                .eq(CrmOpportunity::getDeleted, CrmConstants.DelFlag.NORMAL)
                .orderByDesc(CrmOpportunity::getUpdateTime)));
        workspace.setQuotes(quoteMapper.selectList(new LambdaQueryWrapper<CrmQuote>()
                .eq(CrmQuote::getCustomerId, customerId)
                .eq(CrmQuote::getDeleted, CrmConstants.DelFlag.NORMAL)
                .orderByDesc(CrmQuote::getUpdateTime)));
        workspace.setReceivables(receivableMapper.selectList(new LambdaQueryWrapper<CrmReceivable>()
                .eq(CrmReceivable::getCustomerId, customerId)
                .eq(CrmReceivable::getDeleted, CrmConstants.DelFlag.NORMAL)
                .orderByAsc(CrmReceivable::getDueDate)));
        List<CrmRenewal> renewals = renewalMapper.selectList(new LambdaQueryWrapper<CrmRenewal>()
                .eq(CrmRenewal::getCustomerId, customerId)
                .eq(CrmRenewal::getDeleted, CrmConstants.DelFlag.NORMAL)
                .orderByAsc(CrmRenewal::getCurrentExpireDate));
        List<CrmRenewalVO> renewalVos = renewals.stream().map(CrmRenewalVO::from).toList();
        CrmRenewalRiskEvaluator.enrichAll(renewalVos, sysDictHelper);
        workspace.setRenewals(renewalVos);
        workspace.setTickets(serviceTicketMapper.selectList(new LambdaQueryWrapper<CrmServiceTicket>()
                .eq(CrmServiceTicket::getCustomerId, customerId)
                .eq(CrmServiceTicket::getDeleted, CrmConstants.DelFlag.NORMAL)
                .orderByDesc(CrmServiceTicket::getUpdateTime)));
        // 纯只读计算，零写库副作用
        workspace.setHealthReasons(healthService.evaluate(customer, workspace.getActivities(), renewals,
                workspace.getReceivables(), workspace.getTickets()));
        workspace.setContracts(loadContracts(customerId, degradedModules));
        workspace.setInvoices(loadInvoices(customerId, degradedModules));
        workspace.setProjects(loadProjects(customerId, degradedModules));
        workspace.setBudgets(loadBudgetsBatch(workspace.getProjects(), degradedModules));
        workspace.setDegradedModules(degradedModules);
        workspace.setCrossModuleTodos(buildCrossModuleTodos(workspace));
        workspace.setCrossModuleRisks(buildCrossModuleRisks(customer, workspace));
        workspace.setLinkSummary(buildLinkSummary(workspace));
        return workspace;
    }

    @Override
    public CrmDashboardOverviewVO getDashboardOverview() {
        Long tenantId = UserContext.getTenantId();
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        DataScope dataScope = DataScopeUtils.listScope("dept_id", "owner_id");

        CrmDashboardOverviewVO overview = new CrmDashboardOverviewVO();
        CrmDashboardOverviewVO.KpiMetricsVO metrics = dashboardMapper.selectOverviewMetrics(
                tenantId, monthStart, today, today.plusDays(90), now, dataScope);
        if (metrics != null) {
            overview.setTotalCustomers(metrics.getTotalCustomers());
            overview.setPoolCustomers(metrics.getPoolCustomers());
            overview.setActiveLeads(metrics.getActiveLeads());
            overview.setOpenOpportunities(metrics.getOpenOpportunities());
            overview.setPipelineAmount(safeAmount(metrics.getPipelineAmount()));
            overview.setWonAmountThisMonth(safeAmount(metrics.getWonAmountThisMonth()));
            overview.setPendingReceivableAmount(safeAmount(metrics.getPendingReceivableAmount()));
            overview.setOverdueReceivableAmount(safeAmount(metrics.getOverdueReceivableAmount()));
            overview.setReceivedAmountThisMonth(safeAmount(metrics.getReceivedAmountThisMonth()));
            overview.setOpenTicketCount(metrics.getOpenTicketCount());
            overview.setOverdueTicketCount(metrics.getOverdueTicketCount());
            overview.setExpiringRenewalCount(metrics.getExpiringRenewalCount());
        }

        List<CrmDashboardOverviewVO.StageSummaryVO> rawFunnel = dashboardMapper.selectOpportunityFunnel(tenantId, dataScope);
        Map<String, CrmDashboardOverviewVO.StageSummaryVO> funnelMap = new LinkedHashMap<>();
        for (String stage : List.of(
                CrmConstants.OpportunityStage.LEAD,
                CrmConstants.OpportunityStage.QUALIFIED,
                CrmConstants.OpportunityStage.PROPOSAL,
                CrmConstants.OpportunityStage.NEGOTIATION,
                CrmConstants.OpportunityStage.WON,
                CrmConstants.OpportunityStage.LOST)) {
            CrmDashboardOverviewVO.StageSummaryVO item = new CrmDashboardOverviewVO.StageSummaryVO();
            item.setStage(stage);
            item.setStageLabel(resolveStageLabel(stage));
            item.setCount(0L);
            item.setTotalAmount(BigDecimal.ZERO);
            item.setWeightedAmount(BigDecimal.ZERO);
            funnelMap.put(stage, item);
        }
        if (rawFunnel != null) {
            for (CrmDashboardOverviewVO.StageSummaryVO row : rawFunnel) {
                CrmDashboardOverviewVO.StageSummaryVO target = funnelMap.computeIfAbsent(row.getStage(), stage -> {
                    CrmDashboardOverviewVO.StageSummaryVO created = new CrmDashboardOverviewVO.StageSummaryVO();
                    created.setStage(stage);
                    created.setStageLabel(resolveStageLabel(stage));
                    return created;
                });
                target.setCount(row.getCount());
                target.setTotalAmount(safeAmount(row.getTotalAmount()));
                target.setWeightedAmount(safeAmount(row.getWeightedAmount()));
            }
        }
        overview.setFunnel(new ArrayList<>(funnelMap.values()));

        List<Long> accessibleCustomerIds = accessibleCustomerIds(200);
        overview.setAgingBuckets(buildAgingBuckets(accessibleCustomerIds));
        overview.setTodos(buildLightweightTodos(accessibleCustomerIds));
        overview.setRisks(buildLightweightRisks(accessibleCustomerIds, today, now));
        return overview;
    }

    @Override
    public CrmDashboardSummaryVO getDashboardSummary() {
        CrmDashboardSummaryVO summary = new CrmDashboardSummaryVO();
        summary.setLostAnalysis(lostAnalysisService.report(null, null));
        List<Long> accessibleCustomerIds = accessibleCustomerIds(200);
        summary.setFunnel(buildOpportunityBoard(accessibleCustomerIds));
        if (accessibleCustomerIds.isEmpty()) {
            summary.setAgingBuckets(buildAgingBuckets(accessibleCustomerIds));
            return summary;
        }
        Long tenantId = CrmRecordSupport.tenantId();
        summary.setPendingQuotes(quoteMapper.selectPendingByCustomerIds(tenantId, accessibleCustomerIds, 8));
        summary.setAgingBuckets(buildAgingBuckets(accessibleCustomerIds));

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        List<CrmRenewalVO> renewals = renewalMapper.selectExpiringByCustomerIds(
                tenantId, accessibleCustomerIds, today, today.plusDays(90), 10)
                .stream().map(CrmRenewalVO::from).toList();
        CrmRenewalRiskEvaluator.enrichAll(renewals, sysDictHelper);
        summary.setRenewalWindows(renewals);
        summary.setHighSeverityTickets(serviceTicketMapper.selectHighSeverityOpenByCustomerIds(
                tenantId, accessibleCustomerIds, 10));
        summary.setStaleFollowCustomers(customerMapper.selectStaleFollowByCustomerIds(
                tenantId, accessibleCustomerIds, today.minusDays(6).atStartOfDay(), 10));
        LocalDateTime stalledThreshold = today.minusDays(13).atStartOfDay();
        summary.setStalledOpportunities(opportunityMapper.selectStalledByCustomerIds(
                tenantId, accessibleCustomerIds, stalledThreshold, 10));
        // 不再遍历 buildWorkspace，改由轻量单表查询汇总待办与风险
        summary.setCrossModuleTodos(buildLightweightTodos(accessibleCustomerIds));
        summary.setCrossModuleRisks(buildLightweightRisks(accessibleCustomerIds, today, now));
        return summary;
    }

    @Override
    public CrmDashboardWorkplaceVO getDashboardWorkplace() {
        CrmDashboardWorkplaceVO workplace = new CrmDashboardWorkplaceVO();
        List<Long> accessibleCustomerIds = accessibleCustomerIds(200);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        workplace.setTodos(buildLightweightTodos(accessibleCustomerIds));
        workplace.setRisks(buildLightweightRisks(accessibleCustomerIds, today, now));
        workplace.setActivities(buildDashboardActivities(accessibleCustomerIds));
        return workplace;
    }

    private List<CrmWorkspaceTodoItemVO> buildLightweightTodos(List<Long> accessibleCustomerIds) {
        if (accessibleCustomerIds.isEmpty()) {
            return List.of();
        }
        Long tenantId = CrmRecordSupport.tenantId();
        List<CrmWorkspaceTodoItemVO> todos = new ArrayList<>();
        quoteMapper.selectPendingByCustomerIds(tenantId, accessibleCustomerIds, 4)
                .forEach(item -> todos.add(todo("quote-" + item.getQuoteId(), "CRM", "CRM 报价",
                        item.getQuoteName(), "报价待继续推进", item.getStatus(),
                        "/crm/opportunities", item.getQuoteId(), "CRM_QUOTE")));
        receivableMapper.selectOutstandingByCustomerIds(tenantId, accessibleCustomerIds, 4)
                .forEach(item -> todos.add(todo("receivable-" + item.getReceivableId(), "CRM", "CRM 回款",
                        item.getReceivableName(), "回款未完成或待确认", item.getStatus(),
                        "/crm/receivables", item.getReceivableId(), "CRM_RECEIVABLE")));
        return todos.stream().limit(8).toList();
    }

    private List<CrmWorkspaceRiskItemVO> buildLightweightRisks(List<Long> accessibleCustomerIds, LocalDate today, LocalDateTime now) {
        if (accessibleCustomerIds.isEmpty()) {
            return List.of();
        }
        Long tenantId = CrmRecordSupport.tenantId();
        List<CrmWorkspaceRiskItemVO> risks = new ArrayList<>();
        receivableMapper.selectOverdueByCustomerIds(tenantId, accessibleCustomerIds, today, 4)
                .forEach(item -> risks.add(risk("receivable-" + item.getReceivableId(), "CRM", "逾期回款",
                        item.getReceivableName(), "计划回款日 " + item.getDueDate() + " 已逾期",
                        CrmConstants.HealthLevel.RED, item.getStatus(),
                        "/crm/receivables", item.getReceivableId(), "CRM_RECEIVABLE")));
        serviceTicketMapper.selectSlaRiskOpenByCustomerIds(tenantId, accessibleCustomerIds, now, 4)
                .forEach(item -> risks.add(risk("ticket-" + item.getTicketId(), "CRM", "工单SLA风险",
                        item.getTicketTitle(), "严重度 " + item.getSeverity() + " / 状态 " + item.getStatus(),
                        CrmConstants.HealthLevel.RED, item.getStatus(),
                        "/crm/service", item.getTicketId(), "CRM_SERVICE_TICKET")));
        return risks.stream().limit(8).toList();
    }

    private List<CrmOpportunityBoardColumnVO> buildOpportunityBoard(List<Long> accessibleCustomerIds) {
        if (accessibleCustomerIds.isEmpty()) {
            return defaultOpportunityBoardColumns();
        }
        List<CrmOpportunity> opportunities = opportunityMapper.selectBoardByCustomerIds(
                CrmRecordSupport.tenantId(), accessibleCustomerIds);
        Map<String, CrmOpportunityBoardColumnVO> columns = new LinkedHashMap<>();
        for (String stage : List.of(
                CrmConstants.OpportunityStage.LEAD,
                CrmConstants.OpportunityStage.QUALIFIED,
                CrmConstants.OpportunityStage.PROPOSAL,
                CrmConstants.OpportunityStage.NEGOTIATION,
                CrmConstants.OpportunityStage.WON,
                CrmConstants.OpportunityStage.LOST)) {
            columns.put(stage, createColumn(stage));
        }
        LocalDate today = LocalDate.now();
        for (CrmOpportunity item : opportunities) {
            CrmOpportunityBoardColumnVO column = columns.computeIfAbsent(item.getStage(), this::createColumn);
            CrmOpportunityBoardCardVO card = new CrmOpportunityBoardCardVO();
            card.setOpportunityId(item.getOpportunityId());
            card.setCustomerId(item.getCustomerId());
            card.setCustomerName(item.getCustomerName());
            card.setOpportunityName(item.getOpportunityName());
            card.setExpectedAmount(item.getExpectedAmount());
            card.setWinRate(item.getWinRate());
            card.setOwnerName(item.getOwnerName());
            card.setExpectedSignDate(item.getExpectedSignDate() == null ? null : String.valueOf(item.getExpectedSignDate()));
            LocalDate pivotDate = item.getStageChangedTime() != null ? item.getStageChangedTime().toLocalDate()
                    : item.getUpdateTime() != null ? item.getUpdateTime().toLocalDate()
                    : item.getCreateTime() != null ? item.getCreateTime().toLocalDate() : today;
            card.setStageStayDays((int) ChronoUnit.DAYS.between(pivotDate, today));
            column.getItems().add(card);
            column.setCount(column.getCount() + 1);
            column.setTotalAmount(column.getTotalAmount().add(safeAmount(item.getExpectedAmount())));
        }
        return new ArrayList<>(columns.values());
    }

    private List<CrmOpportunityBoardColumnVO> defaultOpportunityBoardColumns() {
        List<CrmOpportunityBoardColumnVO> columns = new ArrayList<>();
        for (String stage : List.of(
                CrmConstants.OpportunityStage.LEAD,
                CrmConstants.OpportunityStage.QUALIFIED,
                CrmConstants.OpportunityStage.PROPOSAL,
                CrmConstants.OpportunityStage.NEGOTIATION,
                CrmConstants.OpportunityStage.WON,
                CrmConstants.OpportunityStage.LOST)) {
            columns.add(createColumn(stage));
        }
        return columns;
    }

    private CrmOpportunityBoardColumnVO createColumn(String stage) {
        CrmOpportunityBoardColumnVO column = new CrmOpportunityBoardColumnVO();
        column.setStage(stage);
        column.setStageLabel(resolveStageLabel(stage));
        column.setCount(0);
        column.setTotalAmount(BigDecimal.ZERO);
        return column;
    }

    private String resolveStageLabel(String stage) {
        return switch (stage == null ? "" : stage) {
            case CrmConstants.OpportunityStage.LEAD -> "线索";
            case CrmConstants.OpportunityStage.QUALIFIED -> "已确认";
            case CrmConstants.OpportunityStage.PROPOSAL -> "方案报价";
            case CrmConstants.OpportunityStage.NEGOTIATION -> "商务谈判";
            case CrmConstants.OpportunityStage.WON -> "赢单";
            case CrmConstants.OpportunityStage.LOST -> "输单";
            default -> stage;
        };
    }

    private List<CrmReceivableAgingBucketVO> buildAgingBuckets(List<Long> accessibleCustomerIds) {
        List<CrmReceivableAging.Tier> tiers = CrmReceivableAging.loadTiers(sysDictHelper);
        List<CrmReceivable> receivables = accessibleCustomerIds.isEmpty() ? List.of()
                : receivableMapper.selectList(new LambdaQueryWrapper<CrmReceivable>()
                        .eq(CrmReceivable::getDeleted, CrmConstants.DelFlag.NORMAL)
                        .in(CrmReceivable::getCustomerId, accessibleCustomerIds)
                        .gt(CrmReceivable::getOutstandingAmount, BigDecimal.ZERO));
        return CrmReceivableAging.summarize(receivables, tiers, LocalDate.now());
    }

    private List<RemoteProjectLinkVO> loadProjects(Long customerId, List<String> degradedModules) {
        try {
            List<RemoteOaCrmClient.ProjectVO> items = oaSupport.listProjectsByCustomer(customerId);
            return items.stream().map(item -> {
                RemoteProjectLinkVO project = new RemoteProjectLinkVO();
                project.setProjectId(item.getProjectId());
                project.setProjectNo(item.getProjectNo());
                project.setProjectName(item.getProjectName());
                project.setStatus(item.getStatus());
                project.setRiskLevel(item.getRiskLevel());
                project.setBudgetAmount(item.getBudgetAmount());
                project.setActualCostAmount(item.getActualCostAmount());
                project.setSourceType(item.getSourceType());
                project.setSourceId(item.getSourceId());
                project.setSourceName(item.getSourceName());
                return project;
            }).toList();
        } catch (Exception ex) {
            log.warn("loadProjects degraded, customerId={}, err={}", customerId, ex.getMessage());
            degradedModules.add("OA_PROJECT");
            return new ArrayList<>();
        }
    }

    private List<RemoteContractLinkVO> loadContracts(Long customerId, List<String> degradedModules) {
        try {
            List<RemoteOaCrmClient.ContractVO> items = oaSupport.listContractsByCustomer(customerId);
            return items.stream().map(item -> {
                RemoteContractLinkVO contract = new RemoteContractLinkVO();
                contract.setContractId(item.getContractId());
                contract.setContractNo(item.getContractNo());
                contract.setContractName(item.getContractName());
                contract.setStatus(item.getStatus());
                contract.setRiskLevel(item.getRiskLevel());
                contract.setAmount(item.getAmount());
                contract.setInvoiceStatus(item.getInvoiceStatus());
                contract.setProjectId(item.getProjectId());
                contract.setProjectName(item.getProjectName());
                return contract;
            }).toList();
        } catch (Exception ex) {
            log.warn("loadContracts degraded, customerId={}, err={}", customerId, ex.getMessage());
            degradedModules.add("OA_CONTRACT");
            return new ArrayList<>();
        }
    }

    private List<RemoteInvoiceLinkVO> loadInvoices(Long customerId, List<String> degradedModules) {
        try {
            List<RemoteOaCrmClient.InvoiceVO> items = oaSupport.listInvoicesByCustomer(customerId);
            return items.stream().limit(20).map(item -> {
                RemoteInvoiceLinkVO invoice = new RemoteInvoiceLinkVO();
                invoice.setInvoiceId(item.getInvoiceId());
                invoice.setInvoiceDirection(item.getInvoiceDirection());
                invoice.setInvoiceCode(item.getInvoiceCode());
                invoice.setInvoiceNo(item.getInvoiceNo());
                invoice.setInvoiceType(item.getInvoiceType());
                invoice.setGrossAmount(item.getGrossAmount());
                invoice.setStatus(item.getStatus());
                invoice.setReceivableId(item.getReceivableId());
                invoice.setContractId(item.getContractId());
                invoice.setContractNo(item.getContractNo());
                invoice.setExternalLinkUrl(item.getExternalLinkUrl());
                return invoice;
            }).toList();
        } catch (Exception ex) {
            log.warn("loadInvoices degraded, customerId={}, err={}", customerId, ex.getMessage());
            degradedModules.add("OA_INVOICE");
            return new ArrayList<>();
        }
    }

    private List<RemoteBudgetLinkVO> loadBudgetsBatch(List<RemoteProjectLinkVO> projects, List<String> degradedModules) {
        List<Long> projectIds = projects.stream()
                .map(RemoteProjectLinkVO::getProjectId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (projectIds.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<RemoteOaCrmClient.BudgetVO> items = oaSupport.listBudgetsByProjects(projectIds);
            return items.stream().map(item -> {
                RemoteBudgetLinkVO budget = new RemoteBudgetLinkVO();
                budget.setBudgetId(item.getBudgetId());
                budget.setBudgetNo(item.getBudgetNo());
                budget.setBudgetName(item.getBudgetName());
                budget.setProjectId(item.getProjectId());
                budget.setProjectName(item.getProjectName());
                budget.setTotalAmount(item.getTotalAmount());
                budget.setReservedAmount(item.getReservedAmount());
                budget.setActualAmount(item.getActualAmount());
                budget.setAvailableAmount(item.getAvailableAmount());
                budget.setStatus(item.getStatus());
                budget.setThresholdStatus(item.getThresholdStatus());
                return budget;
            }).toList();
        } catch (Exception ex) {
            log.warn("loadBudgetsBatch degraded, projectIds={}, err={}", projectIds, ex.getMessage());
            degradedModules.add("OA_BUDGET");
            return new ArrayList<>();
        }
    }

    private List<CrmWorkspaceTodoItemVO> buildCrossModuleTodos(CrmCustomerWorkspaceVO workspace) {
        List<CrmWorkspaceTodoItemVO> todos = new ArrayList<>();
        workspace.getQuotes().stream()
                .filter(item -> isQuoteTodoStatus(item.getStatus()))
                .limit(3)
                .forEach(item -> todos.add(todo("quote-" + item.getQuoteId(), "CRM", "CRM 报价",
                        item.getQuoteName(), "报价待继续推进", item.getStatus(),
                        "/crm/opportunities", item.getQuoteId(), "CRM_QUOTE")));
        workspace.getContracts().stream()
                .filter(item -> isContractTodoStatus(item.getStatus()))
                .limit(3)
                .forEach(item -> todos.add(todo("contract-" + item.getContractId(), "OA", "OA 合同",
                        item.getContractName(), "合同链路待继续推进", item.getStatus(),
                        "/office/contracts", item.getContractId(), "CONTRACT")));
        workspace.getProjects().stream()
                .filter(item -> isProjectTodoStatus(item.getStatus()))
                .limit(3)
                .forEach(item -> todos.add(todo("project-" + item.getProjectId(), "OA", "OA 项目",
                        item.getProjectName(), "项目草稿或立项待处理", item.getStatus(),
                        "/office/project", item.getProjectId(), "PROJECT")));
        workspace.getBudgets().stream()
                .filter(item -> isBudgetTodoStatus(item.getStatus()))
                .limit(3)
                .forEach(item -> todos.add(todo("budget-" + item.getBudgetId(), "OA", "OA 预算",
                        item.getBudgetName(), "预算草稿或审批待处理", item.getStatus(),
                        "/office/budget", item.getBudgetId(), "BUDGET")));
        workspace.getReceivables().stream()
                .filter(item -> (item.getOutstandingAmount() != null && item.getOutstandingAmount().signum() > 0)
                        || !CrmConstants.ReceivableStatus.RECEIVED.equals(item.getStatus()))
                .limit(3)
                .forEach(item -> todos.add(todo("receivable-" + item.getReceivableId(), "CRM", "CRM 回款",
                        item.getReceivableName(), "回款未完成或待确认", item.getStatus(),
                        "/crm/receivables", item.getReceivableId(), "CRM_RECEIVABLE")));
        return todos.stream().limit(8).toList();
    }

    private List<CrmWorkspaceRiskItemVO> buildCrossModuleRisks(CrmCustomer customer, CrmCustomerWorkspaceVO workspace) {
        List<CrmWorkspaceRiskItemVO> risks = new ArrayList<>();
        workspace.getHealthReasons().stream()
                .filter(item -> !CrmConstants.HealthLevel.GREEN.equalsIgnoreCase(item.getLevel()))
                .forEach(item -> risks.add(risk(item.getCode(), "CRM", "客户健康", item.getName(),
                        customer.getHealthReason(), item.getLevel(), "OPEN",
                        "/crm/customers/" + customer.getCustomerId(), customer.getCustomerId(), "CRM_CUSTOMER")));
        workspace.getBudgets().stream()
                .filter(item -> isBudgetThresholdRisk(item.getThresholdStatus()))
                .forEach(item -> risks.add(risk("budget-" + item.getBudgetId(), "OA", "预算阈值",
                        item.getBudgetName(), "预算执行已进入阈值区间",
                        item.getThresholdStatus(), item.getStatus(),
                        "/office/budget", item.getBudgetId(), "BUDGET")));
        workspace.getInvoices().stream()
                .filter(item -> isInvoiceRiskStatus(item.getStatus()))
                .forEach(item -> risks.add(risk("invoice-" + item.getInvoiceId(), "OA", "发票异常",
                        item.getInvoiceNo(), "发票部分核销或已作废",
                        item.getStatus(), item.getStatus(),
                        "/office/invoice", item.getInvoiceId(), "INVOICE")));
        workspace.getProjects().stream()
                .filter(item -> isProjectRiskLevel(item.getRiskLevel()))
                .forEach(item -> risks.add(risk("project-" + item.getProjectId(), "OA", "项目风险",
                        item.getProjectName(), "项目风险等级已抬高",
                        item.getRiskLevel(), item.getStatus(),
                        "/office/project", item.getProjectId(), "PROJECT")));
        return risks.stream().limit(8).toList();
    }

    private CrmLinkSummaryVO buildLinkSummary(CrmCustomerWorkspaceVO workspace) {
        CrmLinkSummaryVO summary = new CrmLinkSummaryVO();
        summary.setContractCount(workspace.getContracts().size());
        summary.setInvoiceCount(workspace.getInvoices().size());
        summary.setBudgetCount(workspace.getBudgets().size());
        summary.setProjectCount(workspace.getProjects().size());
        summary.setOpenTodoCount(workspace.getCrossModuleTodos().size());
        summary.setOpenRiskCount(workspace.getCrossModuleRisks().size());
        return summary;
    }

    private List<Long> accessibleCustomerIds(int limit) {
        Page<CrmCustomer> page = customerMapper.selectPageByDataScope(
                new Page<>(1, Math.max(1, limit), false),
                new CrmCustomerQueryDTO(),
                DataScopeUtils.listScope("dept_id", "owner_id"));
        if (page.getRecords() == null) {
            return List.of();
        }
        return page.getRecords().stream().map(CrmCustomer::getCustomerId).toList();
    }

    private List<CrmWorkspaceActivityItemVO> buildDashboardActivities(List<Long> accessibleCustomerIds) {
        if (accessibleCustomerIds.isEmpty()) {
            return List.of();
        }
        List<CrmWorkspaceActivityItemVO> activities = new ArrayList<>();
        activityMapper.selectPage(new Page<>(1, 4, false), new LambdaQueryWrapper<CrmActivity>()
                        .eq(CrmActivity::getDeleted, CrmConstants.DelFlag.NORMAL)
                        .in(CrmActivity::getCustomerId, accessibleCustomerIds)
                        .orderByDesc(CrmActivity::getUpdateTime))
                .getRecords()
                .forEach(item -> activities.add(activity(
                        "activity-crm-" + item.getActivityId(),
                        "CRM", "客户活动",
                        item.getSubject(),
                        "活动类型 " + item.getActivityType() + " · 状态 " + item.getStatus(),
                        item.getOwnerName(),
                        item.getUpdateTime() != null ? item.getUpdateTime() : item.getCreateTime(),
                        "/crm/service",
                        item.getActivityId(),
                        "CRM_ACTIVITY")));
        quoteMapper.selectPage(new Page<>(1, 4, false), new LambdaQueryWrapper<CrmQuote>()
                        .eq(CrmQuote::getDeleted, CrmConstants.DelFlag.NORMAL)
                        .in(CrmQuote::getCustomerId, accessibleCustomerIds)
                        .orderByDesc(CrmQuote::getUpdateTime))
                .getRecords()
                .forEach(item -> activities.add(activity(
                        "activity-quote-" + item.getQuoteId(),
                        "CRM", "CRM 报价",
                        item.getQuoteName(),
                        "报价状态变更为 " + item.getStatus(),
                        item.getOwnerName(),
                        item.getUpdateTime() != null ? item.getUpdateTime() : item.getCreateTime(),
                        "/crm/opportunities",
                        item.getQuoteId(),
                        "CRM_QUOTE")));
        return activities.stream()
                .sorted(Comparator.comparing(CrmWorkspaceActivityItemVO::getEventTime,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(8)
                .toList();
    }

    private BigDecimal safeAmount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private CrmWorkspaceTodoItemVO todo(String id, String module, String sourceLabel, String title,
                                        String description, String status, String path,
                                        Long businessId, String businessType) {
        CrmWorkspaceTodoItemVO item = new CrmWorkspaceTodoItemVO();
        item.setId(id);
        item.setModule(module);
        item.setSourceLabel(sourceLabel);
        item.setTitle(title);
        item.setDescription(description);
        item.setStatus(status);
        item.setPath(path);
        item.setBusinessId(businessId);
        item.setBusinessType(businessType);
        return item;
    }

    private CrmWorkspaceRiskItemVO risk(String id, String module, String sourceLabel, String title,
                                        String description, String level, String status, String path,
                                        Long businessId, String businessType) {
        CrmWorkspaceRiskItemVO item = new CrmWorkspaceRiskItemVO();
        item.setId(id);
        item.setModule(module);
        item.setSourceLabel(sourceLabel);
        item.setTitle(title);
        item.setDescription(description);
        item.setLevel(level);
        item.setStatus(status);
        item.setPath(path);
        item.setBusinessId(businessId);
        item.setBusinessType(businessType);
        return item;
    }

    private CrmWorkspaceActivityItemVO activity(String id, String module, String sourceLabel, String title,
                                                String content, String operatorName, LocalDateTime eventTime,
                                                String path, Long businessId, String businessType) {
        CrmWorkspaceActivityItemVO item = new CrmWorkspaceActivityItemVO();
        item.setId(id);
        item.setModule(module);
        item.setSourceLabel(sourceLabel);
        item.setTitle(title);
        item.setContent(content);
        item.setOperatorName(operatorName);
        item.setEventTime(eventTime);
        item.setPath(path);
        item.setBusinessId(businessId);
        item.setBusinessType(businessType);
        return item;
    }

    private boolean isBudgetThresholdRisk(String thresholdStatus) {
        return CrmConstants.BudgetThreshold.WARN.equals(thresholdStatus)
                || CrmConstants.BudgetThreshold.ALERT.equals(thresholdStatus)
                || CrmConstants.BudgetThreshold.BLOCK.equals(thresholdStatus);
    }

    private boolean isQuoteTodoStatus(String status) {
        return CrmConstants.QuoteStatus.PENDING.equals(status)
                || CrmConstants.QuoteStatus.APPROVED.equals(status)
                || CrmConstants.QuoteStatus.SENT.equals(status);
    }

    private boolean isContractTodoStatus(String status) {
        return "DRAFT".equals(status)
                || "PENDING".equals(status)
                || "APPROVED".equals(status)
                || "ACTIVE".equals(status)
                || "SEALING".equals(status);
    }

    private boolean isProjectTodoStatus(String status) {
        return "DRAFT".equals(status)
                || "PENDING".equals(status)
                || "APPROVED".equals(status);
    }

    private boolean isBudgetTodoStatus(String status) {
        return "DRAFT".equals(status)
                || "PENDING".equals(status)
                || "APPROVED".equals(status);
    }

    private boolean isInvoiceRiskStatus(String status) {
        return CrmConstants.InvoiceStatus.WRITEOFF_PARTIAL.equals(status)
                || CrmConstants.InvoiceStatus.VOID.equals(status);
    }

    private boolean isProjectRiskLevel(String riskLevel) {
        return CrmConstants.RiskLevel.HIGH.equals(riskLevel)
                || CrmConstants.RiskLevel.RED.equals(riskLevel)
                || CrmConstants.RiskLevel.MEDIUM.equals(riskLevel);
    }
}
