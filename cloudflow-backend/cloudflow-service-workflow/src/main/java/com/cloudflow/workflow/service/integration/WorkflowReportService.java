package com.cloudflow.workflow.service.integration;

import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.report.PreparedReportQuery;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportRegistry;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.core.report.ReportRow;
import com.cloudflow.common.core.report.ReportValidation;
import com.cloudflow.common.security.report.ReportAccess;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.mapper.WorkflowIntegrationMapper;
import com.cloudflow.workflow.service.approval.AgentRuleService;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 自助 BI 报表服务适配器（保留 WF_INSTANCE / WF_TASK 数据集契约）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowReportService {

    private final WorkflowIntegrationMapper integrationMapper;
    private final WorkflowDirectoryService directoryService;
    private final AgentRuleService agentRuleService;

    public ReportResult query(String code, ReportQuery input) {
        ReportDataset dataset = ReportRegistry.require(code);
        ReportAccess.requireDataset(dataset);
        PreparedReportQuery query = ReportValidation.prepare(dataset, input, LocalDate.now());
        Long tenantId = UserContext.getTenantId();
        Long userId = UserContext.getUserId();
        boolean admin = directoryService.isAdmin(tenantId, userId);

        Set<String> agentInstances = new HashSet<>();
        Set<String> agentTasks = new HashSet<>();
        if (!admin) {
            for (WfTask task : integrationMapper.selectReportProxyTasks(tenantId, userId, query, "WF_INSTANCE".equals(code))) {
                if (agentRuleService.canRead(task, userId)) {
                    agentTasks.add(task.getTaskId());
                    agentInstances.add(task.getInstanceId());
                }
            }
        }
        List<ReportRow> rows = switch (code) {
            case "WF_INSTANCE" -> {
                List<ReportRow> instRows = integrationMapper.selectReportInstances(tenantId, userId, admin, agentInstances, query);
                enrichDeptLabels(tenantId, query, instRows);
                yield instRows;
            }
            case "WF_TASK" -> integrationMapper.selectReportTasks(
                    tenantId, userId, admin, agentTasks,
                    StpUtil.hasPermission("workflow:task:list"),
                    StpUtil.hasPermission("workflow:task:list"), query);
            default -> throw ReportValidation.invalid("工作流服务不提供此数据集: " + code);
        };
        return ReportResult.from(dataset, query, rows);
    }

    private void enrichDeptLabels(Long tenantId, PreparedReportQuery query, List<ReportRow> rows) {
        if (rows == null || rows.isEmpty() || query.dimensions() == null || !query.dimensions().contains("department")) {
            return;
        }
        int idx = query.dimensions().indexOf("department");
        Map<String, String> deptMap = new HashMap<>();
        for (DirectoryDeptVO d : directoryService.listAllTenantDepts(tenantId)) {
            if (d.getDeptId() != null) {
                deptMap.put(String.valueOf(d.getDeptId()), d.getDeptName());
            }
        }
        for (ReportRow row : rows) {
            if (idx == 0 && row.getDimension1() != null && deptMap.containsKey(row.getDimension1())) {
                row.setLabel1(deptMap.get(row.getDimension1()));
            } else if (idx == 1 && row.getDimension2() != null && deptMap.containsKey(row.getDimension2())) {
                row.setLabel2(deptMap.get(row.getDimension2()));
            }
        }
    }
}
