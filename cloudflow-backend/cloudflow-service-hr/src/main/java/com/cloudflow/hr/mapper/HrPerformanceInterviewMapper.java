package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerformanceInterview;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrPerformanceInterviewMapper extends BaseMapper<HrPerformanceInterview> {

    List<HrPerformanceInterview> selectInterviewList(@Param("tenantId") Long tenantId,
                                                     @Param("objectiveId") Long objectiveId,
                                                     @Param("employeeId") Long employeeId,
                                                     @Param("status") String status);
}
