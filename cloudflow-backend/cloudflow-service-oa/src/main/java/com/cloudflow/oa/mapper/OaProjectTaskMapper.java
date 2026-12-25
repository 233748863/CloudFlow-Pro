package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaProjectTaskMapper extends BaseMapper<OaProjectTask> {

    OaProjectTask selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaProjectTask> selectActiveByProjectIdOrderByTaskId(@Param("tenantId") Long tenantId,
                                                             @Param("projectId") Long projectId);

    List<OaProjectTask> selectActiveByProjectIdOrderBySort(@Param("tenantId") Long tenantId,
                                                           @Param("projectId") Long projectId);

    long countActiveChildren(@Param("parentTaskId") Long parentTaskId);

    List<OaProjectTask> selectAvailableTimesheetTasks(@Param("tenantId") Long tenantId,
                                                      @Param("projectId") Long projectId);
}
