package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfTask;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTaskMapper extends BaseMapper<WfTask> {
    WfTask selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);
    List<WfTask> selectByInstanceAndStatus(@Param("tenantId") Long tenantId,
                                           @Param("instanceId") String instanceId,
                                           @Param("status") String status);
    List<WfTask> selectTodoByInstanceAndNode(@Param("tenantId") Long tenantId,
                                             @Param("instanceId") String instanceId,
                                             @Param("nodeKey") String nodeKey);
    List<WfTask> selectTodoByCountersignGroup(@Param("tenantId") Long tenantId,
                                              @Param("countersignGroupId") String countersignGroupId);
    List<WfTask> selectTodoByAssignee(@Param("tenantId") Long tenantId, @Param("assigneeId") Long assigneeId);
    List<WfTask> selectTodoByAgentRule(@Param("tenantId") Long tenantId, @Param("agentRuleId") String agentRuleId);
    long countTodoByAssignee(@Param("tenantId") Long tenantId, @Param("assigneeId") Long assigneeId);
    long countByAssigneeAndStatuses(@Param("tenantId") Long tenantId,
                                    @Param("assigneeId") Long assigneeId,
                                    @Param("statuses") List<String> statuses);
    int cancelAllTodoByInstance(@Param("tenantId") Long tenantId,
                                @Param("instanceId") String instanceId,
                                @Param("completeTime") LocalDateTime completeTime);
    int suspendTodoByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);
    int resumeSuspendedByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);
    int markReadIfNull(@Param("tenantId") Long tenantId,
                       @Param("taskId") String taskId,
                       @Param("readAt") LocalDateTime readAt);
    List<WfTask> selectSlaDueTasks(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
