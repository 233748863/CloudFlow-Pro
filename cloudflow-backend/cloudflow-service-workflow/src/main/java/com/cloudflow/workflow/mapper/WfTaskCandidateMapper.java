package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfTaskCandidate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 任务候选人 Mapper 接口（100% SQL 位于 WfTaskCandidateMapper.xml）。
 */
@Mapper
public interface WfTaskCandidateMapper extends BaseMapper<WfTaskCandidate> {

    List<WfTaskCandidate> selectPendingForTaskForUpdate(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);

    int cancelPendingForUser(@Param("tenantId") Long tenantId, @Param("taskId") String taskId, @Param("userId") Long userId);

    int cancelPendingByTaskId(@Param("taskId") String taskId);

    int cancelPendingByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);

    List<WfTaskCandidate> selectBatchByTaskIds(@Param("taskIds") List<String> taskIds);

    List<WfTaskCandidate> selectPendingByUser(@Param("tenantId") Long tenantId,
                                              @Param("userId") Long userId);

    List<WfTaskCandidate> selectInitiatorSelected(@Param("tenantId") Long tenantId,
                                                  @Param("instanceId") String instanceId,
                                                  @Param("nodeKey") String nodeKey);
}
