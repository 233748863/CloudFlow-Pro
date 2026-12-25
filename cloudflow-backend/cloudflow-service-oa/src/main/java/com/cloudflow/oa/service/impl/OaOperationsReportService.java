package com.cloudflow.oa.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class OaOperationsReportService {

    private final OaOperationsReportMapper reports;
    private final OaRfqAccessService access;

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
        result.setFiling(reports.projectFiling(query));
        result.setGantt(reports.projectGantt(query));
        return result;
    }

    @Transactional(readOnly = true)
    public ProjectEffortReportVO projectEffort(LocalDate from, LocalDate to) {
        OaReportQuery query = period(from, to);
        ProjectEffortReportVO result = new ProjectEffortReportVO();
        result.setLabor(reports.projectLabor(query));
        result.setFiling(reports.projectFiling(query));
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
        result.setByOwner(reports.contractRates(query, "OWNER"));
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
