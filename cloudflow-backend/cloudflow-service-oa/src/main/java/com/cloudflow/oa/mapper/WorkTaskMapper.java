package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.WorkTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 协作任务 Mapper 接口
 */
@Mapper
public interface WorkTaskMapper extends BaseMapper<WorkTask> {

    long countActiveByMilestoneId(@Param("milestoneId") Long milestoneId);

    List<WorkTask> selectMyTasks(@Param("userId") Long userId,
                                 @Param("status") String status);

    int updateTaskStatus(@Param("taskId") Long taskId,
                         @Param("status") String status,
                         @Param("updateTime") LocalDateTime updateTime,
                         @Param("actualStartTime") LocalDateTime actualStartTime,
                         @Param("actualEndTime") LocalDateTime actualEndTime,
                         @Param("progress") BigDecimal progress);

    List<WorkTask> selectByProjectIdOrdered(@Param("projectId") Long projectId);

    int softDeleteByIds(@Param("ids") Collection<Long> ids);

    int updateTreeNode(@Param("taskId") Long taskId,
                       @Param("parentId") Long parentId,
                       @Param("sortOrder") Integer sortOrder,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    WorkTask selectActiveByTaskId(@Param("taskId") Long taskId);

    long countUnfinishedChildren(@Param("parentId") Long parentId);
}
