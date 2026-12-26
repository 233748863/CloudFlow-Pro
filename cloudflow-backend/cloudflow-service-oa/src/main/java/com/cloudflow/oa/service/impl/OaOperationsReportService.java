package com.cloudflow.oa.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.oa.domain.OaPurchaseRfq;
import com.cloudflow.oa.domain.dto.OaReportQuery;
import com.cloudflow.oa.domain.vo.report.AssetReportVO;
import com.cloudflow.oa.domain.vo.report.ContractReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectEffortReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectReportVO;
import com.cloudflow.oa.domain.vo.report.RfqReportVO;
import com.cloudflow.oa.domain.vo.report.SupplierReportVO;
import com.cloudflow.oa.mapper.OaOperationsReportMapper;
import com.cloudflow.oa.service.remote.OaHrQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class OaOperationsReportService {

    private final OaOperationsReportMapper reports;
    private final OaRfqAccessService access;
    private final OaHrQueryClient hrQueryClient;
    private final OaRemoteReferenceService remoteReferenceService;

    @Transactional(readOnly = true)
    public AssetReportVO assets(LocalDate from, LocalDate to) {
        OaReportQuery query = period(from, to);
        AssetReportVO result = new AssetReportVO();
        result.setSummary(reports.assetTotals(query));
        result.setDistribution(reports.assetDistribution(query));
        result.setDepreciation(reports.assetDepreciation(query));
        result.setRepairs(reports.assetRepairs(query));
        return result;
    }

    @Transactional(readOnly = true)
    public SupplierReportVO suppliers(LocalDate from, LocalDate to) {
        OaReportQuery query = period(from, to == null ? LocalDate.now().plusDays(30) : to);
        SupplierReportVO result = new SupplierReportVO();
        result.setStanding(reports.supplierStanding(query));
        result.setScores(reports.supplierScores(query));
        result.setExpiry(reports.supplierExpiry(query));
        result.setPurchases(reports.supplierPurchases(query));
        return result;
    }

    @Transactional(readOnly = true)
    public ProjectReportVO projects(LocalDate from, LocalDate to) {
        OaReportQuery query = period(from, to);
        ProjectReportVO result = new ProjectReportVO();
        result.setCosts(reports.projectCosts(query));
        result.setLabor(reports.projectLabor(query));
        result.setFiling(resolveProjectFiling(query));
        result.setGantt(reports.projectGantt(query));
        return result;
    }

    @Transactional(readOnly = true)
    public ProjectEffortReportVO projectEffort(LocalDate from, LocalDate to) {
        OaReportQuery query = period(from, to);
        ProjectEffortReportVO result = new ProjectEffortReportVO();
        result.setLabor(reports.projectLabor(query));
        result.setFiling(resolveProjectFiling(query));
        result.setGantt(reports.projectGantt(query));
        return result;
    }

    @Transactional(readOnly = true)
    public ContractReportVO contracts(LocalDate from, LocalDate to) {
        OaReportQuery query = scope();
        ContractReportVO result = new ContractReportVO();
        result.setDashboard(reports.contractDashboard(query));
        result.setOverdue(reports.contractOverdue(query));
        result.setByType(reports.contractRates(query, "TYPE"));
        result.setByOwner(resolveOwnerContractRates(query));
        result.setByCounterparty(reports.contractRates(query, "COUNTERPARTY"));
        return result;
    }

    @Transactional(readOnly = true)
    @Audit(name = "查看询价合规经营报表")
    public RfqReportVO rfqs(LocalDate from, LocalDate to) {
        OaReportQuery query = period(from, to);
        query.setRfqIds(reports.selectRfqsInPeriod(query).stream()
                .filter(access::canCompare)
                .map(OaPurchaseRfq::getRfqId)
                .toList());
        RfqReportVO result = new RfqReportVO();
        result.setSummary(reports.rfqStatistics(query));
        result.setSavings(reports.rfqSavings(query));
        result.setResponses(reports.rfqResponses(query));
        result.setNonLowest(reports.rfqNonLowest(query));
        return result;
    }

    private List<ProjectEffortReportVO.FilingRow> resolveProjectFiling(OaReportQuery query) {
        List<ProjectEffortReportVO.FilingRow> rows = reports.projectFiling(query);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<OaOperationsReportMapper.ProjectEmployeeSubmission> submissions = reports.projectTimesheetEmployeePairs(query);
        if (submissions == null || submissions.isEmpty()) {
            return rows;
        }
        Map<Long, Long> employeeToUser = new HashMap<>();
        R<List<OaRemoteModels.EmployeeRefVO>> activeRes = hrQueryClient.activeEmployees(query.getTenantId(), null, null);
        if (activeRes != null && activeRes.isSuccess() && activeRes.getData() != null) {
            for (OaRemoteModels.EmployeeRefVO emp : activeRes.getData()) {
                if (emp != null && emp.getId() != null && emp.getUserId() != null) {
                    employeeToUser.put(emp.getId(), emp.getUserId());
                }
            }
        }
        Set<Long> missingEmployeeIds = new LinkedHashSet<>();
        for (OaOperationsReportMapper.ProjectEmployeeSubmission submission : submissions) {
            if (submission != null && submission.employeeId() != null && !employeeToUser.containsKey(submission.employeeId())) {
                missingEmployeeIds.add(submission.employeeId());
            }
        }
        for (Long empId : missingEmployeeIds) {
            R<OaRemoteModels.EmployeeRefVO> recordRes = hrQueryClient.employeeRecord(empId, query.getTenantId());
            if (recordRes != null && recordRes.isSuccess() && recordRes.getData() != null && recordRes.getData().getUserId() != null) {
                employeeToUser.put(empId, recordRes.getData().getUserId());
            }
        }
        Set<String> submittedProjectUsers = new HashSet<>();
        for (OaOperationsReportMapper.ProjectEmployeeSubmission submission : submissions) {
            if (submission == null || submission.projectId() == null || submission.employeeId() == null) {
                continue;
            }
            Long userId = employeeToUser.get(submission.employeeId());
            if (userId != null) {
                submittedProjectUsers.add(submission.projectId() + ":" + userId);
            }
        }
        for (ProjectEffortReportVO.FilingRow row : rows) {
            if (row == null) {
                continue;
            }
            boolean submitted = row.getProjectId() != null && row.getUserId() != null
                    && submittedProjectUsers.contains(row.getProjectId() + ":" + row.getUserId());
            row.setSubmittedFlag(submitted ? 1 : 0);
        }
        return rows;
    }

    private List<ContractReportVO.RateRow> resolveOwnerContractRates(OaReportQuery query) {
        List<ContractReportVO.RateRow> rows = reports.contractRates(query, "OWNER");
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> ownerIds = new LinkedHashSet<>();
        for (ContractReportVO.RateRow row : rows) {
            if (row != null && StringUtils.hasText(row.getGroupKey()) && row.getGroupKey().matches("\\d+")) {
                ownerIds.add(Long.valueOf(row.getGroupKey()));
            }
        }
        if (!ownerIds.isEmpty()) {
            Map<Long, OaRemoteModels.UserOptionVO> users = remoteReferenceService.userMap(query.getTenantId(), ownerIds, true);
            for (ContractReportVO.RateRow row : rows) {
                if (row == null || !StringUtils.hasText(row.getGroupKey()) || !row.getGroupKey().matches("\\d+")) {
                    continue;
                }
                OaRemoteModels.UserOptionVO owner = users.get(Long.valueOf(row.getGroupKey()));
                if (owner != null && StringUtils.hasText(owner.getNickName())) {
                    row.setGroupName(owner.getNickName());
                }
            }
        }
        rows.sort(Comparator.comparing(ContractReportVO.RateRow::getGroupName, Comparator.nullsFirst(Comparator.naturalOrder())));
        return rows;
    }

    private OaReportQuery period(LocalDate from, LocalDate to) {
        LocalDate start = from == null ? LocalDate.now().minusDays(30) : from;
        LocalDate end = to == null ? LocalDate.now() : to;
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) > 365) {
            throw new ServiceException("查询期间必须为1至366天", 400);
        }
        OaReportQuery query = scope();
        query.setFromDate(start);
        query.setToDate(end);
        return query;
    }

    private OaReportQuery scope() {
        OaReportQuery query = new OaReportQuery();
        query.setTenantId(OaRecordSupport.tenantId());
        query.setUserId(OaRecordSupport.require(UserContext.getUserId(), "报表用户未登录"));
        return query;
    }
}
