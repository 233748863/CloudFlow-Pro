package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerformanceResult;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrPerformanceResultMapper extends BaseMapper<HrPerformanceResult> {

    List<HrPerformanceResult> selectByGoalAndEmployee(@Param("tenantId") Long tenantId,
                                                      @Param("objectiveId") Long objectiveId,
                                                      @Param("assignmentId") Long assignmentId,
                                                      @Param("employeeId") Long employeeId);

    HrPerformanceResult selectLatestByObjectiveAndEmployee(@Param("tenantId") Long tenantId,
                                                           @Param("objectiveId") Long objectiveId,
                                                           @Param("employeeId") Long employeeId);

    long countByObjectiveId(@Param("tenantId") Long tenantId,
                            @Param("objectiveId") Long objectiveId);

    int deleteByAssignmentIds(@Param("tenantId") Long tenantId,
                              @Param("assignmentIds") Collection<Long> assignmentIds);

    List<HrPerformanceResult> selectByObjectiveId(@Param("tenantId") Long tenantId,
                                                  @Param("objectiveId") Long objectiveId);
}
