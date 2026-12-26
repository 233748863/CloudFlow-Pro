package com.cloudflow.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WorkflowImCallbackMapper {
    String history(@Param("tenantId") long tenantId,
                   @Param("callbackId") long callbackId,
                   @Param("taskId") String taskId,
                   @Param("operatorId") long operatorId,
                   @Param("actionType") String actionType);
}
