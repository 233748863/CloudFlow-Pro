package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerformanceResult;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrPerformanceResultMapper extends BaseMapper<HrPerformanceResult> {

    List<HrPerformanceResult> selectByGoalAndEmployee(@Param("tenantId") Long tenantId,
                                                      @Param("objectiveId") Long objectiveId,
                                                      @Param("assignmentId") Long assignmentId,
                                                      @Param("employeeId") Long employeeId);

    HrPerformanceResult selectLatestByObjectiveAndEmployee(@Param("tenantId") Long tenantId,
                                                           @Param("objectiveId") Long objectiveId,
                                                           @Param("employeeId") Long employeeId);
}
