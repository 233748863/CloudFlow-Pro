package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.ProcessInstanceVO;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 工作流实例 Mapper 接口（100% SQL 位于 WfProcessInstanceMapper.xml）。
 */
@Mapper
public interface WfProcessInstanceMapper extends BaseMapper<WfProcessInstance> {

    String selectLatestProcessNumber(@Param("tenantId") Long tenantId, @Param("prefix") String prefix);

    String findProcessNumberCurrent(@Param("tenantId") Long tenantId, @Param("processNo") String processNo);

    WfProcessInstance selectForExecution(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);

    WfProcessInstance selectArchivedForCleanup(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);

    List<String> selectArchivedGatewayInstances(@Param("tenantId") Long tenantId,
                                                @Param("afterId") String afterId,
                                                @Param("limit") int limit);

    List<WfProcessInstance> selectWaitingInstances(@Param("tenantId") Long tenantId,
                                                   @Param("afterId") String afterId,
                                                   @Param("limit") int limit);

    @InterceptorIgnore(tenantLine = "true")
    WfProcessInstance findBusinessInstanceCurrent(@Param("tenantId") Long tenantId, @Param("businessKey") String businessKey);

    List<ProcessInstanceVO> selectBatchWithDefinition(@Param("instanceIds") List<String> instanceIds);

    List<WfProcessInstance> selectActiveByStarterNotLeft(@Param("tenantId") Long tenantId,
                                                         @Param("startUserId") Long startUserId,
                                                         @Param("statuses") Collection<String> statuses);

    int markStarterLeft(@Param("tenantId") Long tenantId,
                        @Param("instanceId") String instanceId,
                        @Param("startUserId") Long startUserId,
                        @Param("statuses") Collection<String> statuses,
                        @Param("nextVersion") int nextVersion);

    long countByDefKeyAndStatuses(@Param("tenantId") Long tenantId,
                                  @Param("processDefKey") String processDefKey,
                                  @Param("statuses") Collection<String> statuses);

    long countByStarter(@Param("tenantId") Long tenantId, @Param("startUserId") Long startUserId);

    List<String> selectIdsByFilter(@Param("tenantId") Long tenantId,
                                   @Param("statuses") Collection<String> statuses,
                                   @Param("keyword") String keyword,
                                   @Param("processDefKey") String processDefKey,
                                   @Param("startUserName") String startUserName);

    WfProcessInstance selectByInstanceIdAndTenant(@Param("instanceId") String instanceId,
                                                  @Param("tenantId") Long tenantId);

    List<WfProcessInstance> selectRunningForHotUpdate(@Param("processDefKey") String processDefKey,
                                                      @Param("statuses") Collection<String> statuses,
                                                      @Param("excludeDefinitionId") String excludeDefinitionId,
                                                      @Param("instanceIds") Collection<String> instanceIds);

    List<WfProcessInstance> selectByInstanceIds(@Param("instanceIds") Collection<String> instanceIds,
                                                @Param("tenantId") Long tenantId);

    long countByDefKeysAndStartUser(@Param("processDefKeys") Collection<String> processDefKeys,
                                    @Param("startUserId") Long startUserId,
                                    @Param("tenantId") Long tenantId);

    List<String> selectIdsByDefKeys(@Param("processDefKeys") Collection<String> processDefKeys,
                                    @Param("tenantId") Long tenantId);

    Page<WfProcessInstance> selectMyInstancesPage(Page<WfProcessInstance> page,
                                                  @Param("startUserId") Long startUserId,
                                                  @Param("tenantId") Long tenantId,
                                                  @Param("status") String status,
                                                  @Param("keyword") String keyword,
                                                  @Param("processDefKey") String processDefKey,
                                                  @Param("priority") String priority,
                                                  @Param("processNo") String processNo,
                                                  @Param("startUserName") String startUserName,
                                                  @Param("startTimeFrom") LocalDateTime startTimeFrom,
                                                  @Param("startTimeTo") LocalDateTime startTimeTo);

    WfProcessInstance selectLatestByBusinessKey(@Param("businessKey") String businessKey,
                                                @Param("tenantId") Long tenantId);

    long countByStartUserAndStatuses(@Param("startUserId") Long startUserId,
                                     @Param("statuses") Collection<String> statuses);

    long countByStatus(@Param("status") String status);

    List<String> selectIdsByStatus(@Param("status") String status);

    List<Map<String, Object>> selectOpenCountsByDefinitionIds(@Param("definitionIds") Collection<String> definitionIds,
                                                              @Param("statuses") Collection<String> statuses);
}
