package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.monitor.PerformanceTimeoutLevelBreakdownItem;
import com.cloudflow.workflow.domain.monitor.TimeoutAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时告警 Mapper
 * 
 * @author CloudFlow Team
 * @since 2026-02-22
 */
@Mapper
public interface TimeoutAlertMapper extends BaseMapper<TimeoutAlert> {

    /**
     * 根据日期统计数量
     */
    Integer countByDate(@Param("startDate") LocalDateTime startDate,
                        @Param("tenantId") Long tenantId);

    /**
     * 根据告警级别统计数量
     */
    Integer countByLevel(@Param("alertLevel") String alertLevel,
                         @Param("tenantId") Long tenantId);

    /**
     * 查询超时告警列表
     */
    List<TimeoutAlert> selectTimeoutAlerts(@Param("alertType") String alertType,
                                          @Param("alertLevel") String alertLevel,
                                          @Param("resolved") Boolean resolved,
                                          @Param("tenantId") Long tenantId);

    /**
     * 查询未解决的告警
     */
    List<TimeoutAlert> selectUnresolved(@Param("tenantId") Long tenantId);

    /**
     * 按级别查询告警
     */
    List<TimeoutAlert> selectByLevel(@Param("tenantId") Long tenantId, 
                                     @Param("level") String level);

    /**
     * 按处理人查询告警
     */
    List<TimeoutAlert> selectByAssignee(@Param("tenantId") Long tenantId, 
                                        @Param("assigneeId") Long assigneeId);

    /**
     * 查询超时等级分布。
     */
    List<PerformanceTimeoutLevelBreakdownItem> selectTimeoutLevelBreakdown(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("processDefKey") String processDefKey,
            @Param("tenantId") Long tenantId
    );

    List<TimeoutAlert> selectActiveByTarget(@Param("tenantId") Long tenantId,
                                            @Param("alertType") String alertType,
                                            @Param("targetId") String targetId);

    List<TimeoutAlert> selectAllActiveOrdered(@Param("tenantId") Long tenantId);

    Page<TimeoutAlert> selectTimeoutAlertsPage(Page<TimeoutAlert> page,
                                               @Param("alertType") String alertType,
                                               @Param("alertLevel") String alertLevel,
                                               @Param("resolved") Boolean resolved,
                                               @Param("tenantId") Long tenantId);

    Page<TimeoutAlert> selectEscalationTasksPage(Page<TimeoutAlert> page,
                                                 @Param("tenantId") Long tenantId,
                                                 @Param("escalatedToId") Long escalatedToId);
}
