package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import com.cloudflow.workflow.domain.WfTaskHistory;
import com.cloudflow.workflow.domain.vo.TaskDetailVO;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 任务审批历史 Mapper 接口（100% SQL 位于 WfTaskHistoryMapper.xml）。
 */
@Mapper
public interface WfTaskHistoryMapper extends BaseMapper<WfTaskHistory> {

    List<WfTaskHistory> selectTaskForUpdate(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);

    String selectLatestTaskAction(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);

    List<TaskDetailVO> selectBatchByInstanceIds(@Param("instanceIds") List<String> instanceIds);

    int countParticipantByInstance(@Param("tenantId") Long tenantId,
                                   @Param("instanceId") String instanceId,
                                   @Param("userId") Long userId);

    List<WfTaskHistory> selectByInstanceAndActions(@Param("tenantId") Long tenantId,
                                                   @Param("instanceId") String instanceId,
                                                   @Param("actions") Collection<String> actions);

    List<WfTaskHistory> selectByInstanceOrdered(@Param("tenantId") Long tenantId,
                                                @Param("instanceId") String instanceId);

    List<WfTaskHistory> selectByTaskIdOrdered(@Param("tenantId") Long tenantId,
                                              @Param("taskId") String taskId);

    Long countCompletedByOwner(@Param("tenantId") Long tenantId,
                               @Param("userId") Long userId,
                               @Param("startTime") LocalDateTime startTime,
                               @Param("endTime") LocalDateTime endTime);

    Double selectAvgDurationSecondsByOwner(@Param("tenantId") Long tenantId,
                                           @Param("userId") Long userId);

    Page<WfTaskHistory> selectDoneHistoryPage(Page<WfTaskHistory> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("userId") Long userId,
                                              @Param("instanceIds") Collection<String> instanceIds,
                                              @Param("startTimeFrom") LocalDateTime startTimeFrom,
                                              @Param("startTimeTo") LocalDateTime startTimeTo);

    WfTaskHistory selectLatestByTaskId(@Param("taskId") String taskId);

    Long countByInstanceAndNode(@Param("instanceId") String instanceId, @Param("nodeKey") String nodeKey);

    List<WfTaskHistory> selectByInstanceIdsOrdered(@Param("instanceIds") Collection<String> instanceIds);

    List<WfTaskHistory> selectByInstanceAndActorDesc(@Param("tenantId") Long tenantId,
                                                     @Param("instanceId") String instanceId,
                                                     @Param("userId") Long userId);
}
