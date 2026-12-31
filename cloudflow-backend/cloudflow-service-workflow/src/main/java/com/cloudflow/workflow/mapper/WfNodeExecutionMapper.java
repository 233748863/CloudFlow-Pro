package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfNodeExecutionMapper extends BaseMapper<WfNodeExecution> {
    List<WfNodeExecution> selectByInstanceId(@Param("tenantId") Long tenantId,
                                             @Param("instanceId") String instanceId);
    WfNodeExecution selectLatestByInstanceAndNode(@Param("tenantId") Long tenantId,
                                                  @Param("instanceId") String instanceId,
                                                  @Param("nodeKey") String nodeKey);
    int selectMaxAttemptNo(@Param("tenantId") Long tenantId,
                           @Param("instanceId") String instanceId,
                           @Param("nodeKey") String nodeKey);
    int cancelRunningByInstance(@Param("tenantId") Long tenantId,
                                @Param("instanceId") String instanceId,
                                @Param("endTime") LocalDateTime endTime);
    List<WfNodeExecution> selectRunningTimers(@Param("limit") int limit);
}
