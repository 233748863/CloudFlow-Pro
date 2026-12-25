package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.vo.dashboard.HrDashboardOverviewVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface HrDashboardMapper {

    long countActiveEmployees(@Param("tenantId") Long tenantId);

    long countProbationEmployees(@Param("tenantId") Long tenantId);

    long countPendingLifecycleByType(@Param("tenantId") Long tenantId, @Param("type") String type);

    long countOpenRequisitions(@Param("tenantId") Long tenantId);

    long sumOpenHeadcountGap(@Param("tenantId") Long tenantId);

    long countTodayAbnormalAttendance(@Param("tenantId") Long tenantId, @Param("today") LocalDate today);

    long countPendingTimeRequests(@Param("tenantId") Long tenantId);

    long countPendingAppeals(@Param("tenantId") Long tenantId);

    long countPendingOvertime(@Param("tenantId") Long tenantId);

    long countPendingAdvances(@Param("tenantId") Long tenantId);

    long countExpiringContracts(@Param("tenantId") Long tenantId,
                                @Param("fromDate") LocalDate fromDate,
                                @Param("toDate") LocalDate toDate);

    long countExpiringProbation(@Param("tenantId") Long tenantId,
                                @Param("fromDate") LocalDate fromDate,
                                @Param("toDate") LocalDate toDate);

    BigDecimal sumLatestPayrollNet(@Param("tenantId") Long tenantId);

    List<HrDashboardOverviewVO.DepartmentCount> selectDepartmentBreakdown(@Param("tenantId") Long tenantId);

    List<HrDashboardOverviewVO.MonthlyFlow> selectMonthlyHires(@Param("tenantId") Long tenantId,
                                                               @Param("fromDate") LocalDate fromDate);

    List<HrDashboardOverviewVO.MonthlyFlow> selectMonthlyResigns(@Param("tenantId") Long tenantId,
                                                                 @Param("fromDate") LocalDate fromDate);

    List<HrDashboardOverviewVO.ExpiryAlert> selectExpiringContractAlerts(@Param("tenantId") Long tenantId,
                                                                         @Param("fromDate") LocalDate fromDate,
                                                                         @Param("toDate") LocalDate toDate);

    List<HrDashboardOverviewVO.ExpiryAlert> selectExpiringProbationAlerts(@Param("tenantId") Long tenantId,
                                                                          @Param("fromDate") LocalDate fromDate,
                                                                          @Param("toDate") LocalDate toDate);
}
