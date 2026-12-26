package com.cloudflow.hr.service;

import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.report.PreparedReportQuery;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportRegistry;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.core.report.ReportRow;
import com.cloudflow.common.core.report.ReportValidation;
import com.cloudflow.common.datascope.DataScopeHandle;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.report.ReportDataScope;
import com.cloudflow.common.security.report.ReportAccess;
import com.cloudflow.hr.client.HrAuthReferenceClient;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import com.cloudflow.hr.mapper.HrReportMapper;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HrReportService {
    private final HrReportMapper mapper;
    private final DataScopeHandle scopeHandle;
    private final HrAuthReferenceClient authReferenceClient;

    public ReportResult query(String code, ReportQuery input) {
        ReportDataset dataset = ReportRegistry.require(code);
        ReportAccess.requireDataset(dataset);
        PreparedReportQuery query = ReportValidation.prepare(dataset, input, LocalDate.now());
        ReportDataScope scope = "HR_LEAVE".equals(code) && !StpUtil.hasPermission("hr:leave:list")
                ? ReportDataScope.self() : ReportDataScope.resolve(scopeHandle, DataScopeUtils.listScope("dept_id", "user_id"));
        Long tenantId = UserContext.getTenantId();
        List<ReportRow> rows = switch (code) {
            case "HR_ATTENDANCE" -> enrichDepartmentLabels(tenantId, query, mapper.attendance(tenantId, scope, query));
            case "HR_LEAVE" -> mapper.leave(tenantId, scope, query);
            default -> throw ReportValidation.invalid("该服务不提供此数据集");
        };
        return ReportResult.from(dataset, query, rows);
    }

    private List<ReportRow> enrichDepartmentLabels(Long tenantId, PreparedReportQuery query, List<ReportRow> rows) {
        if (rows == null || rows.isEmpty() || query.dimensions() == null || query.dimensions().isEmpty()) {
            return rows;
        }
        boolean dim1Dept = "DEPARTMENT".equals(query.dimensions().get(0));
        boolean dim2Dept = query.dimensions().size() > 1 && "DEPARTMENT".equals(query.dimensions().get(1));
        if (!dim1Dept && !dim2Dept) {
            return rows;
        }
        Set<Long> deptIds = new LinkedHashSet<>();
        for (ReportRow row : rows) {
            if (dim1Dept) {
                parseLongId(row.getDimension1(), deptIds);
            }
            if (dim2Dept) {
                parseLongId(row.getDimension2(), deptIds);
            }
        }
        if (deptIds.isEmpty()) {
            return rows;
        }
        HrRemoteModels.DeptQueryReq req = new HrRemoteModels.DeptQueryReq();
        req.setTenantId(tenantId);
        req.setOnlyActive(false);
        req.setDeptIds(new ArrayList<>(deptIds));
        R<List<HrRemoteModels.DeptDetailVO>> resp = authReferenceClient.listDepts(req);
        Map<String, String> deptNames = new LinkedHashMap<>();
        if (resp != null && resp.isSuccess() && resp.getData() != null) {
            for (HrRemoteModels.DeptDetailVO d : resp.getData()) {
                if (d.getDeptId() != null) {
                    deptNames.put(String.valueOf(d.getDeptId()), d.getDeptName());
                }
            }
        }
        for (ReportRow row : rows) {
            if (dim1Dept && row.getDimension1() != null) {
                row.setLabel1(deptNames.get(row.getDimension1()));
            }
            if (dim2Dept && row.getDimension2() != null) {
                row.setLabel2(deptNames.get(row.getDimension2()));
            }
        }
        return rows;
    }

    private void parseLongId(String raw, Set<Long> target) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        try {
            target.add(Long.valueOf(raw.trim()));
        } catch (NumberFormatException ignored) {
            // 忽略非数字维度值
        }
    }
}
