package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.vo.workplace.WorkplaceOverviewVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 综合办公工作台单接口聚合只读 Mapper（100% SQL 归位 XML）
 */
@Mapper
public interface WorkplaceOverviewMapper {

    List<WorkplaceOverviewVO.ScheduleItem> selectTodaySchedules(@Param("tenantId") Long tenantId,
                                                                @Param("userId") Long userId,
                                                                @Param("dayStart") LocalDateTime dayStart,
                                                                @Param("dayEnd") LocalDateTime dayEnd,
                                                                @Param("limit") int limit);

    int countTodaySchedules(@Param("tenantId") Long tenantId,
                            @Param("userId") Long userId,
                            @Param("dayStart") LocalDateTime dayStart,
                            @Param("dayEnd") LocalDateTime dayEnd);

    List<WorkplaceOverviewVO.AnnouncementItem> selectRecentAnnouncements(@Param("tenantId") Long tenantId,
                                                                         @Param("userId") Long userId,
                                                                         @Param("limit") int limit);

    int countUnreadAnnouncements(@Param("tenantId") Long tenantId,
                                 @Param("userId") Long userId);

    List<WorkplaceOverviewVO.MessageItem> selectRecentMessages(@Param("tenantId") Long tenantId,
                                                               @Param("userId") Long userId,
                                                               @Param("limit") int limit);

    int countUnreadMessages(@Param("tenantId") Long tenantId,
                            @Param("userId") Long userId);

    List<WorkplaceOverviewVO.RiskAlertItem> selectActiveRiskAlerts(@Param("tenantId") Long tenantId,
                                                                   @Param("limit") int limit);

    int countActiveRiskAlerts(@Param("tenantId") Long tenantId);

    List<WorkplaceOverviewVO.DailyTrendItem> selectDailyMessageTrends(@Param("tenantId") Long tenantId,
                                                                      @Param("startTime") LocalDateTime startTime,
                                                                      @Param("endTime") LocalDateTime endTime);

    List<WorkplaceOverviewVO.DailyTrendItem> selectDailyContractTrends(@Param("tenantId") Long tenantId,
                                                                       @Param("startTime") LocalDateTime startTime,
                                                                       @Param("endTime") LocalDateTime endTime);

    List<WorkplaceOverviewVO.DailyTrendItem> selectDailyRiskTrends(@Param("tenantId") Long tenantId,
                                                                   @Param("startTime") LocalDateTime startTime,
                                                                   @Param("endTime") LocalDateTime endTime);

    List<WorkplaceOverviewVO.DailyTrendItem> selectDailyTaskTrends(@Param("tenantId") Long tenantId,
                                                                   @Param("startTime") LocalDateTime startTime,
                                                                   @Param("endTime") LocalDateTime endTime);

    List<WorkplaceOverviewVO.CategoryStatItem> selectRiskLevelStats(@Param("tenantId") Long tenantId);

    List<WorkplaceOverviewVO.CategoryStatItem> selectContractTypeStats(@Param("tenantId") Long tenantId);

    List<WorkplaceOverviewVO.CategoryStatItem> selectTaskStatusStats(@Param("tenantId") Long tenantId);

    List<WorkplaceOverviewVO.CategoryStatItem> selectAssetStatusStats(@Param("tenantId") Long tenantId);

    WorkplaceOverviewVO.BudgetUsageSummary selectBudgetSummary(@Param("tenantId") Long tenantId);

    List<WorkplaceOverviewVO.CategoryStatItem> selectBudgetTopSubjects(@Param("tenantId") Long tenantId,
                                                                       @Param("limit") int limit);
}
