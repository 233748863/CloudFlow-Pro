package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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

    int updateActualHoursByVersion(@Param("taskId") Long taskId,
                                   @Param("tenantId") Long tenantId,
                                   @Param("version") Integer version,
                                   @Param("nextVersion") Integer nextVersion,
                                   @Param("actualHours") BigDecimal actualHours,
                                   @Param("updateBy") String updateBy,
                                   @Param("updateTime") LocalDateTime updateTime);

    int updateParentAndActualEnd(@Param("taskId") Long taskId,
                                 @Param("parentTaskId") Long parentTaskId,
                                 @Param("actualEnd") LocalDateTime actualEnd);

    int updateRefreshedNode(@Param("task") OaProjectTask task,
                            @Param("tenantId") Long tenantId,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("groupNode") boolean groupNode);

    int updateTreeNodePosition(@Param("task") OaProjectTask task,
                               @Param("tenantId") Long tenantId,
                               @Param("nextVersion") Integer nextVersion);

    int softDeleteByVersion(@Param("taskId") Long taskId,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    int updateBaselineByVersion(@Param("taskId") Long taskId,
                                @Param("tenantId") Long tenantId,
                                @Param("version") Integer version,
                                @Param("nextVersion") Integer nextVersion,
                                @Param("baselineStart") LocalDateTime baselineStart,
                                @Param("baselineEnd") LocalDateTime baselineEnd,
                                @Param("updateBy") String updateBy,
                                @Param("updateTime") LocalDateTime updateTime);
}
