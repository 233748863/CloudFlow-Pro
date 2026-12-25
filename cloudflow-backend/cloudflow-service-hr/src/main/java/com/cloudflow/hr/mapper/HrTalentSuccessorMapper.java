package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTalentSuccessor;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTalentSuccessorMapper extends BaseMapper<HrTalentSuccessor> {

    List<HrTalentSuccessor> selectByPlan(@Param("tenantId") Long tenantId,
                                         @Param("planId") Long planId);

    long countActiveByPlan(@Param("tenantId") Long tenantId,
                           @Param("planId") Long planId);

    long countByPlanAndEmployee(@Param("tenantId") Long tenantId,
                                @Param("planId") Long planId,
                                @Param("employeeId") Long employeeId);

    List<HrTalentSuccessor> selectActiveByPlan(@Param("tenantId") Long tenantId,
                                               @Param("planId") Long planId);
}
