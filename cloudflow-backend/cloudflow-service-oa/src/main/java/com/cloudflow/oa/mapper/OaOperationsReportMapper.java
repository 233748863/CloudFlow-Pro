package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.OaPurchaseRfq;
import com.cloudflow.oa.domain.dto.OaReportQuery;
import com.cloudflow.oa.domain.vo.report.AssetReportVO;
import com.cloudflow.oa.domain.vo.report.ContractReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectEffortReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectReportVO;
import com.cloudflow.oa.domain.vo.report.RfqReportVO;
import com.cloudflow.oa.domain.vo.report.SupplierReportVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaOperationsReportMapper {

    List<AssetReportVO.TotalRow> assetTotals(@Param("query") OaReportQuery query);
    List<AssetReportVO.DistributionRow> assetDistribution(@Param("query") OaReportQuery query);
    List<AssetReportVO.DepreciationRow> assetDepreciation(@Param("query") OaReportQuery query);
    List<AssetReportVO.RepairRow> assetRepairs(@Param("query") OaReportQuery query);

    List<SupplierReportVO.StandingRow> supplierStanding(@Param("query") OaReportQuery query);
    List<SupplierReportVO.ScoreRow> supplierScores(@Param("query") OaReportQuery query);
    List<SupplierReportVO.ExpiryRow> supplierExpiry(@Param("query") OaReportQuery query);
    List<SupplierReportVO.PurchaseRow> supplierPurchases(@Param("query") OaReportQuery query);

    List<ProjectReportVO.CostRow> projectCosts(@Param("query") OaReportQuery query);
    List<ProjectEffortReportVO.LaborRow> projectLabor(@Param("query") OaReportQuery query);
    List<ProjectEffortReportVO.FilingRow> projectFiling(@Param("query") OaReportQuery query);
    List<ProjectEmployeeSubmission> projectTimesheetEmployeePairs(@Param("query") OaReportQuery query);
    List<ProjectEffortReportVO.GanttRow> projectGantt(@Param("query") OaReportQuery query);

    List<ContractReportVO.DashboardRow> contractDashboard(@Param("query") OaReportQuery query);
    List<ContractReportVO.OverdueRow> contractOverdue(@Param("query") OaReportQuery query);
    List<ContractReportVO.RateRow> contractRates(@Param("query") OaReportQuery query, @Param("dimension") String dimension);

    List<OaPurchaseRfq> selectRfqsInPeriod(@Param("query") OaReportQuery query);
    List<RfqReportVO.SummaryRow> rfqStatistics(@Param("query") OaReportQuery query);
    List<RfqReportVO.SavingsRow> rfqSavings(@Param("query") OaReportQuery query);
    List<RfqReportVO.ResponseRow> rfqResponses(@Param("query") OaReportQuery query);
    List<RfqReportVO.NonLowestRow> rfqNonLowest(@Param("query") OaReportQuery query);

    record ProjectEmployeeSubmission(Long projectId, Long employeeId) { }
}
