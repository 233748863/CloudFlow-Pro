package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerformanceAssignment;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface HrPerformanceAssignmentMapper extends BaseMapper<HrPerformanceAssignment> {

    HrPerformanceAssignment selectScopedById(@Param("tenantId") Long tenantId,
                                             @Param("id") Long id);

    List<HrPerformanceAssignment> selectByObjectiveId(@Param("tenantId") Long tenantId,
                                                      @Param("objectiveId") Long objectiveId);

    int deleteByCycleAndObjective(@Param("tenantId") Long tenantId,
                                  @Param("cycleId") Long cycleId,
                                  @Param("objectiveId") Long objectiveId);

    List<HrPerformanceAssignment> selectByCycleOrderAsc(@Param("tenantId") Long tenantId,
                                                        @Param("cycleId") Long cycleId);

    List<HrPerformanceAssignment> selectByParentIdOrderAsc(@Param("tenantId") Long tenantId,
                                                           @Param("parentId") Long parentId);

    int deleteByParentId(@Param("tenantId") Long tenantId,
                         @Param("parentId") Long parentId);

    int updateActualValue(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("actualValue") BigDecimal actualValue,
                          @Param("updateTime") LocalDateTime updateTime);
}
