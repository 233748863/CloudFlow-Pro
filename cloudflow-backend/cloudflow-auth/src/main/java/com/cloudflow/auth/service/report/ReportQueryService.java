package com.cloudflow.auth.service.report;

import com.alibaba.ttl.threadpool.TtlExecutors;
import com.cloudflow.auth.domain.report.ReportDefinitionView;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.report.PreparedReportQuery;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportRegistry;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.core.report.ReportValidation;
import feign.FeignException;
import jakarta.annotation.PreDestroy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

@Service
@RequiredArgsConstructor
public class ReportQueryService {
    private final ReportDatasetService datasets;
    private final ReportDefinitionService definitions;
    private final CrmReportClient crm;
    private final OaReportClient oa;
    private final HrReportClient hr;
    private final WorkflowReportClient workflow;
    private ReportSemanticRuntimeEnricher semanticRuntimeEnricher;

    @Autowired(required = false)
    public void setSemanticRuntimeEnricher(ReportSemanticRuntimeEnricher semanticRuntimeEnricher) {
        this.semanticRuntimeEnricher = semanticRuntimeEnricher;
    }

    private final ExecutorService dashboardExecutor = TtlExecutors.getTtlExecutorService(
            Executors.newFixedThreadPool(8));

    @PreDestroy
    public void shutdownExecutor() {
        dashboardExecutor.shutdown();
    }

    public ReportResult query(String code, ReportQuery input) {
        datasets.require(code);
        ReportDataset dataset = ReportRegistry.require(code);
        PreparedReportQuery prepared = ReportValidation.prepare(dataset, input, LocalDate.now());
        ReportQuery effective = toEffectiveQuery(prepared, input);
        R<ReportResult> response = invokeRemote(dataset, code, effective);
        datasets.require(code);
        ReportResult validated = validateRemoteResult(dataset, code, prepared, response);
        return semanticRuntimeEnricher == null ? validated : semanticRuntimeEnricher.enrich(dataset, validated);
    }

    /**
     * 仪表盘批量并发渲染：单次请求并发聚合仪表盘下所有可见图表数据，消除前端 61 次串行请求风暴。
     */
    public ReportDefinitionView.DashboardRender renderDashboard(
            String dashboardId,
            ReportDefinitionView.DashboardRenderRequest request) {
        ReportDefinitionView.Dashboard dashboard = definitions.dashboard(dashboardId);
        List<ReportDefinitionView.Item> items = dashboard.items() == null ? List.of() : dashboard.items();
        if (items.isEmpty()) {
            return new ReportDefinitionView.DashboardRender(dashboard, List.of());
        }

        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        List<CompletableFuture<ReportDefinitionView.DashboardChartRender>> futures = new ArrayList<>(items.size());
        LocalDate today = LocalDate.now();

        for (ReportDefinitionView.Item item : items) {
            if (!"AVAILABLE".equals(item.availability()) || item.chart() == null) {
                futures.add(CompletableFuture.completedFuture(new ReportDefinitionView.DashboardChartRender(
                        item.chartId(), item.gridX(), item.gridY(), item.gridW(), item.gridH(),
                        item.chart(), item.availability(), null, resolveUnavailableReason(item.availability()))));
                continue;
            }
            ReportDefinitionView.Chart chart = item.chart();
            String datasetCode = chart.datasetCode();
            ReportDataset dataset;
            PreparedReportQuery prepared;
            ReportQuery effective;
            try {
                datasets.require(datasetCode);
                dataset = ReportRegistry.require(datasetCode);
                ReportQuery mergedQuery = applyDateOverride(chart.query(), dataset, request);
                prepared = ReportValidation.prepare(dataset, mergedQuery, today);
                effective = toEffectiveQuery(prepared, mergedQuery);
            } catch (ServiceException ex) {
                futures.add(CompletableFuture.completedFuture(new ReportDefinitionView.DashboardChartRender(
                        item.chartId(), item.gridX(), item.gridY(), item.gridW(), item.gridH(),
                        chart, item.availability(), null, ex.getMessage())));
                continue;
            }

            final ReportDataset finalDataset = dataset;
            final PreparedReportQuery finalPrepared = prepared;
            final ReportQuery finalEffective = effective;
            CompletableFuture<ReportDefinitionView.DashboardChartRender> future = CompletableFuture.supplyAsync(() -> {
                RequestAttributes previous = RequestContextHolder.getRequestAttributes();
                if (requestAttributes != null) {
                    RequestContextHolder.setRequestAttributes(requestAttributes, false);
                }
                try {
                    R<ReportResult> response = invokeRemote(finalDataset, datasetCode, finalEffective);
                    ReportResult validated = validateRemoteResult(finalDataset, datasetCode, finalPrepared, response);
                    ReportResult result = semanticRuntimeEnricher == null
                            ? validated
                            : semanticRuntimeEnricher.enrich(finalDataset, validated);
                    return new ReportDefinitionView.DashboardChartRender(
                            item.chartId(), item.gridX(), item.gridY(), item.gridW(), item.gridH(),
                            chart, item.availability(), result, null);
                } catch (ServiceException ex) {
                    return new ReportDefinitionView.DashboardChartRender(
                            item.chartId(), item.gridX(), item.gridY(), item.gridW(), item.gridH(),
                            chart, item.availability(), null, ex.getMessage());
                } catch (RuntimeException ex) {
                    return new ReportDefinitionView.DashboardChartRender(
                            item.chartId(), item.gridX(), item.gridY(), item.gridW(), item.gridH(),
                            chart, item.availability(), null, "图表数据加载失败");
                } finally {
                    if (previous != null) {
                        RequestContextHolder.setRequestAttributes(previous, false);
                    } else {
                        RequestContextHolder.resetRequestAttributes();
                    }
                }
            }, dashboardExecutor);
            futures.add(future);
        }

        List<ReportDefinitionView.DashboardChartRender> rendered = futures.stream()
                .map(CompletableFuture::join)
                .toList();
        return new ReportDefinitionView.DashboardRender(dashboard, rendered);
    }

    private ReportQuery applyDateOverride(
            ReportQuery original,
            ReportDataset dataset,
            ReportDefinitionView.DashboardRenderRequest request) {
        if (original == null || request == null || !dataset.timeBased()) {
            return original;
        }
        String startDate = StringUtils.hasText(request.startDate()) ? request.startDate().trim() : original.startDate();
        String endDate = StringUtils.hasText(request.endDate()) ? request.endDate().trim() : original.endDate();
        return new ReportQuery(original.dimensions(), original.measures(), original.filters(),
                original.sorts(), original.limitRows(), startDate, endDate);
    }

    private ReportQuery toEffectiveQuery(PreparedReportQuery prepared, ReportQuery input) {
        return new ReportQuery(
                prepared.dimensions(),
                prepared.measures(),
                input == null ? null : input.filters(),
                prepared.sorts(),
                prepared.limitRows(),
                prepared.startDate() == null ? null : prepared.startDate().toString(),
                prepared.endDate() == null ? null : prepared.endDate().toString());
    }

    private R<ReportResult> invokeRemote(ReportDataset dataset, String code, ReportQuery effective) {
        try {
            return switch (dataset.module()) {
                case "crm" -> crm.query(code, effective);
                case "oa" -> oa.query(code, effective);
                case "hr" -> hr.query(code, effective);
                case "workflow" -> workflow.query(code, effective);
                default -> throw ReportValidation.invalid("数据集来源服务未注册");
            };
        } catch (FeignException exception) {
            throw new ServiceException("报表源服务暂不可用或查询超时，请缩小范围后重试", exception.status() == 403 ? 403 : 503);
        }
    }

    private ReportResult validateRemoteResult(
            ReportDataset dataset,
            String code,
            PreparedReportQuery prepared,
            R<ReportResult> response) {
        if (response == null) {
            throw new ServiceException("报表源服务未返回结果", 503);
        }
        if (!response.isSuccess()) {
            int status = response.getCode();
            throw new ServiceException(
                    status == 400 ? "源记录未通过金额或冲正链校验，未返回统计结果" : "报表查询失败或权限已经变化",
                    List.of(400, 401, 403, 409, 429, 504).contains(status) ? status : 503);
        }
        ReportResult result = response.getData();
        if (result == null || !code.equals(result.datasetCode()) || result.rows() == null
                || result.rows().size() > prepared.limitRows() || result.limitRows() != prepared.limitRows()
                || !ReportResult.from(dataset, prepared, List.of()).columns().equals(result.columns())
                || !Objects.equals(prepared.startDate(), result.startDate())
                || !Objects.equals(prepared.endDate(), result.endDate())
                || "OA_EXPENSE".equals(code) != (result.missingDates() != null)) {
            throw new ServiceException("报表源服务结果与注册契约不一致", 503);
        }
        return result;
    }

    private String resolveUnavailableReason(String availability) {
        if ("NO_DATA_PERMISSION".equals(availability)) {
            return "缺少源业务数据权限";
        }
        if ("NO_DEFINITION_ACCESS".equals(availability)) {
            return "图表定义不可访问或已删除";
        }
        if ("DISABLED".equals(availability)) {
            return "数据集已停用";
        }
        return "图表配置无效";
    }
}
