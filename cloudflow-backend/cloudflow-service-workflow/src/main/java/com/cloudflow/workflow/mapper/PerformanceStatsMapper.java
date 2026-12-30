package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.monitor.PerformanceStats;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 性能统计 Mapper
 * 
 * @author CloudFlow Team
 * @since 2026-02-22
 */
@Mapper
public interface PerformanceStatsMapper extends BaseMapper<PerformanceStats> {

    int lockAnomalyScanBucket(@Param("tenantId") Long tenantId, @Param("statDate") LocalDate statDate,
                              @Param("processDefKey") String processDefKey, @Param("processName") String processName);

    /**
     * 查询性能统计数据
     */
    List<PerformanceStats> selectPerformanceStats(@Param("startDate") LocalDate startDate,
                                                  @Param("endDate") LocalDate endDate,
                                                  @Param("processDefKey") String processDefKey,
                                                  @Param("tenantId") Long tenantId);

    /**
     * 重算单日单流程性能快照。
     */
    PerformanceStats selectPerformanceSnapshot(@Param("tenantId") Long tenantId,
                                               @Param("statDate") LocalDate statDate,
                                               @Param("processDefKey") String processDefKey);

    PerformanceStats selectByTenantDateAndKey(@Param("tenantId") Long tenantId,
                                              @Param("statDate") LocalDate statDate,
                                              @Param("processDefKey") String processDefKey);
}
