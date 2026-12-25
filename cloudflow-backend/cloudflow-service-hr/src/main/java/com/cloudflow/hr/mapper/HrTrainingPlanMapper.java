package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingPlan;
import org.apache.ibatis.annotations.Param;

public interface HrTrainingPlanMapper extends BaseMapper<HrTrainingPlan> {

    IPage<HrTrainingPlan> selectPlanPage(Page<HrTrainingPlan> page,
                                         @Param("tenantId") Long tenantId,
                                         @Param("keyword") String keyword,
                                         @Param("status") String status);
}
