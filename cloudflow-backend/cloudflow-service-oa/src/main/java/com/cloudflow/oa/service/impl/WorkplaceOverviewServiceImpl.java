package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.vo.workplace.RemoteWorkflowPendingVO;
import com.cloudflow.oa.domain.vo.workplace.WorkplaceOverviewVO;
import com.cloudflow.oa.mapper.WorkplaceOverviewMapper;
import com.cloudflow.oa.service.WorkplaceOverviewService;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.RemoteWorkflowService;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 综合办公工作台首页单接口聚合只读服务实现（彻底消除旧版 8 接口瀑布流）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkplaceOverviewServiceImpl implements WorkplaceOverviewService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final WorkplaceOverviewMapper workplaceOverviewMapper;
    private final RemoteWorkflowService remoteWorkflowService;
    private final OaAuthReferenceClient authReferenceClient;

    @Override
    public WorkplaceOverviewVO getOverview() {
        Long tenantId = UserContext.getTenantId();
        Long userId = UserContext.getUserId();
        List<String> degradedModules = new ArrayList<>();

        WorkplaceOverviewVO.Metrics metrics = new WorkplaceOverviewVO.Metrics();
        List<WorkplaceOverviewVO.QuickTaskItem> pendingApprovals = Collections.emptyList();

        try {
            R<RemoteWorkflowPendingVO> wfRes = remoteWorkflowService.getWorkplacePending(
                    SecurityConstants.INNER_CALL_VALUE, "cloudflow-service-oa", userId, 5);
            if (wfRes != null && wfRes.isSuccess() && wfRes.getData() != null) {
                RemoteWorkflowPendingVO pending = wfRes.getData();
                metrics.setPendingApprovals(pending.getPendingCount());
                metrics.setOverdueApprovals(pending.getOverdueCount());
                pendingApprovals = pending.getItems() != null ? pending.getItems() : Collections.emptyList();
            } else {
                degradedModules.add("workflow");
            }
        } catch (RuntimeException ex) {
            log.warn("聚合工作台待办审批失败，标记 workflow 降级: {}", ex.getMessage());
            degradedModules.add("workflow");
        }

        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.atTime(LocalTime.MAX);

        List<WorkplaceOverviewVO.ScheduleItem> todaySchedules =
                workplaceOverviewMapper.selectTodaySchedules(tenantId, userId, dayStart, dayEnd, 8);
        int todayScheduleCount = workplaceOverviewMapper.countTodaySchedules(tenantId, userId, dayStart, dayEnd);
        metrics.setTodaySchedules(todayScheduleCount);

        List<WorkplaceOverviewVO.AnnouncementItem> announcements =
                workplaceOverviewMapper.selectRecentAnnouncements(tenantId, userId, 6);
        int unreadAnnouncements = workplaceOverviewMapper.countUnreadAnnouncements(tenantId, userId);
        metrics.setUnreadAnnouncements(unreadAnnouncements);

        List<WorkplaceOverviewVO.MessageItem> recentMessages = Collections.emptyList();
        int unreadMessages = 0;
        try {
            R<List<OaRemoteModels.MessageRecordVO>> msgRes = authReferenceClient.listInternalMessages(tenantId, userId, false, 20);
            if (msgRes != null && msgRes.isSuccess() && msgRes.getData() != null) {
                recentMessages = msgRes.getData().stream()
                        .sorted(Comparator
                                .comparingInt((OaRemoteModels.MessageRecordVO m) -> m.getReadFlag() != null ? m.getReadFlag() : 0)
                                .thenComparing(m -> m.getSendTime() != null ? m.getSendTime() : m.getCreateTime(),
                                        Comparator.nullsLast(Comparator.reverseOrder())))
                        .limit(8)
                        .map(this::toMessageItem)
                        .toList();
            }
            R<Long> unreadRes = authReferenceClient.countUnreadInternalMessages(tenantId, userId);
            if (unreadRes != null && unreadRes.isSuccess() && unreadRes.getData() != null) {
                unreadMessages = Math.toIntExact(unreadRes.getData());
            }
        } catch (RuntimeException ex) {
            log.warn("聚合工作台站内消息失败，标记 message 降级: {}", ex.getMessage());
            degradedModules.add("message");
        }
        metrics.setUnreadMessages(unreadMessages);

        List<WorkplaceOverviewVO.RiskAlertItem> riskAlerts =
                workplaceOverviewMapper.selectActiveRiskAlerts(tenantId, 6);
        int activeRisks = workplaceOverviewMapper.countActiveRiskAlerts(tenantId);
        metrics.setActiveRisks(activeRisks);

        WorkplaceOverviewVO overview = new WorkplaceOverviewVO();
        overview.setMetrics(metrics);
        overview.setAnalytics(buildAnalytics(tenantId, today, degradedModules));
        overview.setPendingApprovals(pendingApprovals);
        overview.setTodaySchedules(todaySchedules != null ? todaySchedules : Collections.emptyList());
        overview.setAnnouncements(announcements != null ? announcements : Collections.emptyList());
        overview.setRecentMessages(recentMessages != null ? recentMessages : Collections.emptyList());
        overview.setRiskAlerts(riskAlerts != null ? riskAlerts : Collections.emptyList());
        overview.setShortcuts(buildDefaultShortcuts());
        overview.setDegradedModules(degradedModules);
        return overview;
    }

    private WorkplaceOverviewVO.Analytics buildAnalytics(Long tenantId, LocalDate today, List<String> degradedModules) {
        WorkplaceOverviewVO.Analytics analytics = new WorkplaceOverviewVO.Analytics();
        try {
            LocalDate startDay = today.minusDays(13);
            LocalDateTime rangeStart = startDay.atStartOfDay();
            LocalDateTime rangeEnd = today.atTime(LocalTime.MAX);

            Map<String, WorkplaceOverviewVO.DailyTrendItem> trendMap = new LinkedHashMap<>();
            for (int offset = 0; offset < 14; offset++) {
                String dateKey = startDay.plusDays(offset).format(DATE_FORMATTER);
                WorkplaceOverviewVO.DailyTrendItem point = new WorkplaceOverviewVO.DailyTrendItem();
                point.setDate(dateKey);
                point.setMessageCount(0);
                point.setContractAmount(BigDecimal.ZERO);
                point.setContractCount(0);
                point.setRiskCount(0);
                point.setTaskCount(0);
                trendMap.put(dateKey, point);
            }

            R<List<OaRemoteModels.DailyCountVO>> messageTrendsRes =
                    authReferenceClient.listDailyMessageTrends(tenantId, null, startDay, today);
            if (messageTrendsRes != null && messageTrendsRes.isSuccess() && messageTrendsRes.getData() != null) {
                for (OaRemoteModels.DailyCountVO row : messageTrendsRes.getData()) {
                    WorkplaceOverviewVO.DailyTrendItem target = trendMap.get(row.getStatDate());
                    if (target != null && row.getCountValue() != null) {
                        target.setMessageCount(Math.toIntExact(row.getCountValue()));
                    }
                }
            }

            List<WorkplaceOverviewVO.DailyTrendItem> contractTrends =
                    workplaceOverviewMapper.selectDailyContractTrends(tenantId, rangeStart, rangeEnd);
            if (contractTrends != null) {
                for (WorkplaceOverviewVO.DailyTrendItem row : contractTrends) {
                    WorkplaceOverviewVO.DailyTrendItem target = trendMap.get(row.getDate());
                    if (target != null) {
                        target.setContractCount(row.getContractCount());
                        target.setContractAmount(row.getContractAmount() != null ? row.getContractAmount() : BigDecimal.ZERO);
                    }
                }
            }

            List<WorkplaceOverviewVO.DailyTrendItem> riskTrends =
                    workplaceOverviewMapper.selectDailyRiskTrends(tenantId, rangeStart, rangeEnd);
            if (riskTrends != null) {
                for (WorkplaceOverviewVO.DailyTrendItem row : riskTrends) {
                    WorkplaceOverviewVO.DailyTrendItem target = trendMap.get(row.getDate());
                    if (target != null) {
                        target.setRiskCount(row.getRiskCount());
                    }
                }
            }

            List<WorkplaceOverviewVO.DailyTrendItem> taskTrends =
                    workplaceOverviewMapper.selectDailyTaskTrends(tenantId, rangeStart, rangeEnd);
            if (taskTrends != null) {
                for (WorkplaceOverviewVO.DailyTrendItem row : taskTrends) {
                    WorkplaceOverviewVO.DailyTrendItem target = trendMap.get(row.getDate());
                    if (target != null) {
                        target.setTaskCount(row.getTaskCount());
                    }
                }
            }

            analytics.setDailyTrends(new ArrayList<>(trendMap.values()));

            List<WorkplaceOverviewVO.CategoryStatItem> riskLevelStats =
                    workplaceOverviewMapper.selectRiskLevelStats(tenantId);
            analytics.setRiskLevelStats(riskLevelStats != null ? riskLevelStats : Collections.emptyList());

            List<WorkplaceOverviewVO.CategoryStatItem> contractTypeStats =
                    workplaceOverviewMapper.selectContractTypeStats(tenantId);
            analytics.setContractTypeStats(contractTypeStats != null ? contractTypeStats : Collections.emptyList());

            List<WorkplaceOverviewVO.CategoryStatItem> taskStatusStats =
                    workplaceOverviewMapper.selectTaskStatusStats(tenantId);
            analytics.setTaskStatusStats(taskStatusStats != null ? taskStatusStats : Collections.emptyList());

            List<WorkplaceOverviewVO.CategoryStatItem> assetStatusStats =
                    workplaceOverviewMapper.selectAssetStatusStats(tenantId);
            analytics.setAssetStatusStats(assetStatusStats != null ? assetStatusStats : Collections.emptyList());

            WorkplaceOverviewVO.BudgetUsageSummary budgetSummary =
                    workplaceOverviewMapper.selectBudgetSummary(tenantId);
            if (budgetSummary == null) {
                budgetSummary = new WorkplaceOverviewVO.BudgetUsageSummary();
                budgetSummary.setTotalBudget(BigDecimal.ZERO);
                budgetSummary.setUsedAmount(BigDecimal.ZERO);
                budgetSummary.setReservedAmount(BigDecimal.ZERO);
                budgetSummary.setAvailableAmount(BigDecimal.ZERO);
            }
            List<WorkplaceOverviewVO.CategoryStatItem> topSubjects =
                    workplaceOverviewMapper.selectBudgetTopSubjects(tenantId, 4);
            budgetSummary.setTopSubjects(topSubjects != null ? topSubjects : Collections.emptyList());
            analytics.setBudgetUsage(budgetSummary);
        } catch (RuntimeException ex) {
            log.warn("聚合工作台可视化指标失败，标记 analytics 降级: {}", ex.getMessage());
            degradedModules.add("analytics");
            analytics.setDailyTrends(Collections.emptyList());
            analytics.setRiskLevelStats(Collections.emptyList());
            analytics.setContractTypeStats(Collections.emptyList());
            analytics.setTaskStatusStats(Collections.emptyList());
            analytics.setAssetStatusStats(Collections.emptyList());
        }
        return analytics;
    }

    private List<WorkplaceOverviewVO.ShortcutItem> buildDefaultShortcuts() {
        List<WorkplaceOverviewVO.ShortcutItem> list = new ArrayList<>();
        list.add(shortcut("approval-center", "审批中心", "处理待办与查看流转", "/workflow/tasks", "checks", "流程"));
        list.add(shortcut("crm-customers", "客户管理", "客户列表与360视图", "/crm/customers", "building", "CRM"));
        list.add(shortcut("launch-flow", "发起申请", "新建请假/用印/采购流", "/workplace", "send", "流程"));
        list.add(shortcut("contracts", "合同台账", "合同履约与审批状态", "/office/contracts", "file-text", "OA"));
        list.add(shortcut("expense", "费用报销", "差旅与日常报销申报", "/expense/claim", "receipt", "财务"));
        list.add(shortcut("schedule", "我的日程", "会议预约与日程安排", "/schedule", "calendar", "协同"));
        return list;
    }

    private WorkplaceOverviewVO.MessageItem toMessageItem(OaRemoteModels.MessageRecordVO row) {
        WorkplaceOverviewVO.MessageItem item = new WorkplaceOverviewVO.MessageItem();
        item.setRecordId(row.getRecordId());
        item.setTitle(row.getTitle());
        item.setContent(row.getContent());
        item.setMessageCategory(row.getMessageCategory());
        item.setBizType(row.getBizType());
        item.setLinkUrl(row.getLinkUrl());
        item.setReadFlag(row.getReadFlag() != null ? row.getReadFlag() : 0);
        item.setSendTime(row.getSendTime() != null ? row.getSendTime() : row.getCreateTime());
        return item;
    }

    private WorkplaceOverviewVO.ShortcutItem shortcut(String id, String label, String description,
                                                      String path, String iconKey, String category) {
        WorkplaceOverviewVO.ShortcutItem item = new WorkplaceOverviewVO.ShortcutItem();
        item.setId(id);
        item.setLabel(label);
        item.setDescription(description);
        item.setPath(path);
        item.setIconKey(iconKey);
        item.setCategory(category);
        return item;
    }
}
