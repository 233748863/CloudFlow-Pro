package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingInstructor;
import org.apache.ibatis.annotations.Param;

public interface HrTrainingInstructorMapper extends BaseMapper<HrTrainingInstructor> {

    IPage<HrTrainingInstructor> selectInstructorPage(Page<HrTrainingInstructor> page,
                                                     @Param("tenantId") Long tenantId,
                                                     @Param("keyword") String keyword,
                                                     @Param("status") String status,
                                                     @Param("employeeId") Long employeeId);
}
