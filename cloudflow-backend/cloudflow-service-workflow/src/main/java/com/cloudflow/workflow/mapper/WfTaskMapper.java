package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.vo.TaskDetailVO;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 工作流任务 Mapper 接口（100% SQL 位于 WfTaskMapper.xml）。
 */
@Mapper
public interface WfTaskMapper extends BaseMapper<WfTask> {

    WfTask selectForUpdate(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);

    List<WfTask> selectInstanceForUpdate(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);

    List<WfTask> selectSignMembersForUpdate(@Param("tenantId") Long tenantId,
                                            @Param("instanceId") String instanceId,
                                            @Param("reference") String reference);

    List<TaskDetailVO> selectBatchByIds(@Param("taskIds") List<String> taskIds);

    List<WfTask> selectByInstanceAndStatus(@Param("tenantId") Long tenantId,
                                           @Param("instanceId") String instanceId,
                                           @Param("status") String status);

    List<WfTask> selectByInstanceNodeAndStatus(@Param("tenantId") Long tenantId,
                                               @Param("instanceId") String instanceId,
                                               @Param("nodeKey") String nodeKey,
                                               @Param("status") String status);

    List<WfTask> selectByParentTaskId(@Param("tenantId") Long tenantId,
                                      @Param("parentTaskId") String parentTaskId,
                                      @Param("status") String status);

    List<WfTask> selectByCountersignGroup(@Param("tenantId") Long tenantId,
                                          @Param("countersignGroupId") String countersignGroupId,
                                          @Param("status") String status);

    List<WfTask> selectDueSlaTasks(@Param("tenantId") Long tenantId,
                                   @Param("now") LocalDateTime now,
                                   @Param("limit") int limit);

    int updateSlaCheckTime(@Param("taskId") String taskId,
                           @Param("dueTime") LocalDateTime dueTime,
                           @Param("nextCheckTime") LocalDateTime nextCheckTime);

    int clearSlaCheckTime(@Param("taskId") String taskId);

    int cancelTasksByInstance(@Param("tenantId") Long tenantId,
                              @Param("instanceId") String instanceId,
                              @Param("excludeTaskId") String excludeTaskId);

    int countTodoByAssignee(@Param("tenantId") Long tenantId, @Param("assignee") Long assignee);

    int countByInstanceAndStatus(@Param("tenantId") Long tenantId,
                                 @Param("instanceId") String instanceId,
                                 @Param("status") String status);

    List<WfTask> selectTodoByAssignee(@Param("tenantId") Long tenantId, @Param("assignee") Long assignee);

    List<WfTask> selectTodoByProxyUser(@Param("tenantId") Long tenantId, @Param("proxyUserId") Long proxyUserId);

    List<WfTask> selectTodoByAgentSettingId(@Param("tenantId") Long tenantId,
                                            @Param("agentSettingId") String agentSettingId);

    List<WfTask> selectTodoByInstanceIds(@Param("tenantId") Long tenantId,
                                         @Param("instanceIds") Collection<String> instanceIds);

    List<WfTask> selectByDisabledFromUser(@Param("tenantId") Long tenantId,
                                          @Param("disabledFromUserId") Long disabledFromUserId);

    List<WfTask> selectUnclaimedTodoByRoleTokens(@Param("tenantId") Long tenantId,
                                                 @Param("status") String status);

    int countByInstanceAndAssignee(@Param("tenantId") Long tenantId,
                                   @Param("instanceId") String instanceId,
                                   @Param("assignee") Long assignee);

    List<WfTask> selectTodoByInstanceAndProxy(@Param("tenantId") Long tenantId,
                                              @Param("instanceId") String instanceId,
                                              @Param("proxyUserId") Long proxyUserId);

    int updateBindingByVersion(@Param("tenantId") Long tenantId,
                               @Param("taskId") String taskId,
                               @Param("status") String status,
                               @Param("expectedVersion") int expectedVersion,
                               @Param("proxyUserId") Long proxyUserId,
                               @Param("agentSettingId") String agentSettingId);

    int bumpVersionIfTodo(@Param("tenantId") Long tenantId,
                          @Param("taskId") String taskId,
                          @Param("expectedVersion") int expectedVersion);

    List<WfTask> selectTodoPageByAssignee(@Param("tenantId") Long tenantId,
                                          @Param("assignee") Long assignee,
                                          @Param("offset") long offset,
                                          @Param("limit") long limit);

    List<WfTask> selectByInstanceCandidateStatus(@Param("tenantId") Long tenantId,
                                                 @Param("instanceId") String instanceId,
                                                 @Param("candidateRoles") String candidateRoles,
                                                 @Param("status") String status);

    List<WfTask> selectByCandidateRoles(@Param("candidateRoles") String candidateRoles);

    int deleteByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);

    List<WfTask> selectTodoForOffboard(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    int transferOffboardTask(@Param("tenantId") Long tenantId,
                             @Param("taskId") String taskId,
                             @Param("expectedVersion") Integer expectedVersion,
                             @Param("directlyAssigned") boolean directlyAssigned,
                             @Param("fromUserId") Long fromUserId,
                             @Param("disabledReleaseEventId") String disabledReleaseEventId,
                             @Param("successorUserId") Long successorUserId,
                             @Param("successorName") String successorName,
                             @Param("taskType") String taskType,
                             @Param("nextVersion") int nextVersion);

    long countTodoByAssigneeSince(@Param("tenantId") Long tenantId,
                                  @Param("assignee") Long assignee,
                                  @Param("since") LocalDateTime since);

    long countTimeoutTodoByAssignee(@Param("tenantId") Long tenantId,
                                    @Param("assignee") Long assignee);

    List<WfTask> selectAllTodoByTenant(@Param("tenantId") Long tenantId);

    Page<WfTask> selectTodoTasksPage(Page<WfTask> page,
                                     @Param("tenantId") Long tenantId,
                                     @Param("assignee") Long assignee,
                                     @Param("receivedTaskIds") Collection<String> receivedTaskIds,
                                     @Param("instanceIds") Collection<String> instanceIds,
                                     @Param("startTimeFrom") LocalDateTime startTimeFrom,
                                     @Param("startTimeTo") LocalDateTime startTimeTo);

    List<WfTask> selectByInstanceForCancel(@Param("instanceId") String instanceId,
                                           @Param("candidateRoles") String candidateRoles,
                                           @Param("excludeTaskId") String excludeTaskId);

    long countByInstanceNodeAssignee(@Param("instanceId") String instanceId,
                                     @Param("nodeKey") String nodeKey,
                                     @Param("assignee") Long assignee);

    List<WfTask> selectTodoByInstanceNodeAssignee(@Param("instanceId") String instanceId,
                                                  @Param("nodeKey") String nodeKey,
                                                  @Param("assignee") Long assignee);

    List<WfTask> selectTodoByInstanceAndActor(@Param("tenantId") Long tenantId,
                                              @Param("instanceId") String instanceId,
                                              @Param("userId") Long userId);

    int releaseDisabledUserTask(@Param("tenantId") Long tenantId,
                                @Param("taskId") String taskId,
                                @Param("userId") Long userId,
                                @Param("assigneeName") String assigneeName,
                                @Param("nextVersion") int nextVersion,
                                @Param("sourceEventId") String sourceEventId);

    WfTask selectEarliestByInstanceAndStatuses(@Param("instanceId") String instanceId,
                                               @Param("statuses") Collection<String> statuses);

    long countByInstanceIdsAndAssignee(@Param("instanceIds") Collection<String> instanceIds,
                                       @Param("assignee") Long assignee);

    List<WfTask> selectByInstanceAndStatuses(@Param("instanceId") String instanceId,
                                             @Param("statuses") Collection<String> statuses);

    long countByTenantInstanceAndStatuses(@Param("tenantId") Long tenantId,
                                          @Param("instanceId") String instanceId,
                                          @Param("statuses") Collection<String> statuses);

    long countByAssigneeAndStatuses(@Param("assignee") Long assignee,
                                    @Param("statuses") Collection<String> statuses);

    long countByStatus(@Param("status") String status);

    List<String> selectDistinctInstanceIdsByStatus(@Param("instanceIds") Collection<String> instanceIds,
                                                   @Param("status") String status);

    int deleteByInstanceId(@Param("instanceId") String instanceId);

    long countByInstanceId(@Param("instanceId") String instanceId);

    long countByTenantInstanceAndOptionalStatus(@Param("tenantId") Long tenantId,
                                                @Param("instanceId") String instanceId,
                                                @Param("status") String status);
}
