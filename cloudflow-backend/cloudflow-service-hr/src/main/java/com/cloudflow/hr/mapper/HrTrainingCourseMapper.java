package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingCourse;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrTrainingCourseMapper extends BaseMapper<HrTrainingCourse> {

    IPage<HrTrainingCourse> selectCoursePage(Page<HrTrainingCourse> page,
                                             @Param("tenantId") Long tenantId,
                                             @Param("keyword") String keyword,
                                             @Param("status") String status);

    Page<HrTrainingCourse> selectSkillCoursesPage(Page<HrTrainingCourse> page,
                                                  @Param("tenantId") Long tenantId,
                                                  @Param("keyword") String keyword);

    List<HrTrainingCourse> selectActiveByIds(@Param("ids") Collection<Long> ids);
}
