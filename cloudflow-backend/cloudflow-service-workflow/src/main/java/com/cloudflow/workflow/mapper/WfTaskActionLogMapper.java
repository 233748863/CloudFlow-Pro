package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTaskActionLogMapper extends BaseMapper<WfTaskActionLog> {
    List<WfTaskActionLog> selectByInstanceId(@Param("tenantId") Long tenantId,
                                             @Param("instanceId") String instanceId);
    WfTaskActionLog selectLatestByTaskAndType(@Param("tenantId") Long tenantId,
                                              @Param("taskId") String taskId,
                                              @Param("actionType") String actionType);
    String selectLatestActionByTask(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);
    WfTaskActionLog selectLatestSignatureByOperator(@Param("tenantId") Long tenantId,
                                                    @Param("operatorId") Long operatorId);
    WfTaskActionLog selectByDedupKey(@Param("tenantId") Long tenantId,
                                     @Param("sourceDedupKey") String sourceDedupKey);
    List<Long> selectApprovedOperatorsByInstance(@Param("tenantId") Long tenantId,
                                                 @Param("instanceId") String instanceId);
}
