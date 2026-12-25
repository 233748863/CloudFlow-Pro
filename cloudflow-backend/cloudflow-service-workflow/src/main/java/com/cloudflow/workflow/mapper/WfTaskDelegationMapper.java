package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfTaskDelegation;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTaskDelegationMapper extends BaseMapper<WfTaskDelegation> {

    WfTaskDelegation selectForUpdate(@Param("tenantId") Long tenantId,
                                     @Param("delegationId") String delegationId);

    int finishActiveSettingRelations(@Param("tenantId") Long tenantId,
                                     @Param("taskId") String taskId,
                                     @Param("status") String status);

    int cancelActiveByTaskId(@Param("taskId") String taskId,
                             @Param("endTime") LocalDateTime endTime);

    int cancelActiveByInstance(@Param("tenantId") Long tenantId,
                               @Param("instanceId") String instanceId,
                               @Param("endTime") LocalDateTime endTime);
}
