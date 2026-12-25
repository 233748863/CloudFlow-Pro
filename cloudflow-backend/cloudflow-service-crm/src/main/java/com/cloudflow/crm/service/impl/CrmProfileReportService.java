package com.cloudflow.crm.service.impl;

import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.common.datascope.DataScopeHandle;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmProfileReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
public class CrmProfileReportService {
    private final CrmProfileReportMapper reportMapper;
    private final DataScopeHandle dataScopeHandle;

    public Map<String, Object> report(String dimension) {
        if (!Set.of("territory", "segment", "industry", "score").contains(dimension)) {
            throw new CrmBusinessException("分层统计维度无效");
        }
        DataScope scope = DataScopeUtils.listScope("dept_id", "owner_id");
        boolean allScope = Boolean.TRUE.equals(dataScopeHandle.calcScope(scope));
        Long scopeUserId = scope.getUserId();
        List<Long> scopeDeptIds = scope.getDeptList();

        Map<String, Long> funnel = new LinkedHashMap<>();
        for (String stage : List.of("NEW", "CONTACTED", "QUALIFYING", "QUALIFIED", "DISQUALIFIED", "CONVERTED")) {
            funnel.put(stage, 0L);
        }
        for (CrmProfileReportMapper.BucketCount row : reportMapper.selectLeadFunnel(allScope, scopeUserId, scopeDeptIds)) {
            if (row != null && row.getBucket() != null) {
                funnel.merge(row.getBucket(), row.getCnt() == null ? 0L : row.getCnt(), Long::sum);
            }
        }

        Map<String, Long> leadCounts = toCountMap(reportMapper.selectLeadDistribution(dimension, allScope, scopeUserId, scopeDeptIds));
        Map<String, Long> customerCounts = "score".equals(dimension)
                ? Map.of()
                : toCountMap(reportMapper.selectCustomerDistribution(dimension, allScope, scopeUserId, scopeDeptIds));

        Set<String> keys = new TreeSet<>(leadCounts.keySet());
        keys.addAll(customerCounts.keySet());
        List<Map<String, Object>> distribution = keys.stream()
                .map(key -> Map.<String, Object>of(
                        "name", key,
                        "leads", leadCounts.getOrDefault(key, 0L),
                        "customers", customerCounts.getOrDefault(key, 0L)))
                .toList();
        return Map.of("funnel", funnel, "distribution", distribution);
    }

    private Map<String, Long> toCountMap(List<CrmProfileReportMapper.BucketCount> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        if (rows == null) {
            return map;
        }
        for (CrmProfileReportMapper.BucketCount row : rows) {
            if (row == null) {
                continue;
            }
            String key = (row.getBucket() == null || row.getBucket().isBlank()) ? "未设置" : row.getBucket();
            map.merge(key, row.getCnt() == null ? 0L : row.getCnt(), Long::sum);
        }
        return map;
    }
}
