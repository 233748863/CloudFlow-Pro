package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrPerformanceObjective;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HrPerformanceObjectiveMapper extends BaseMapper<HrPerformanceObjective> {

    int updateMetricConfig(@Param("tenantId") Long tenantId,
                           @Param("id") Long id,
                           @Param("metricConfig") JsonNode metricConfig,
                           @Param("updateTime") LocalDateTime updateTime);

    List<HrPerformanceObjective> selectByCycleOrderAsc(@Param("tenantId") Long tenantId,
                                                       @Param("cycleId") Long cycleId);

    HrPerformanceObjective selectScopedById(@Param("tenantId") Long tenantId,
                                            @Param("id") Long id);

    IPage<HrPerformanceObjective> selectObjectivePage(Page<HrPerformanceObjective> page,
                                                      @Param("tenantId") Long tenantId,
                                                      @Param("keyword") String keyword,
                                                      @Param("status") String status,
                                                      @Param("ownerEmployeeIds") Collection<Long> ownerEmployeeIds);

    List<String> selectStatusesByTenant(@Param("tenantId") Long tenantId);

    int updatePlanSubmission(@Param("tenantId") Long tenantId,
                             @Param("id") Long id,
                             @Param("planProcessInstanceId") String planProcessInstanceId,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    int updateResultSubmission(@Param("tenantId") Long tenantId,
                               @Param("id") Long id,
                               @Param("resultProcessInstanceId") String resultProcessInstanceId,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);
}
