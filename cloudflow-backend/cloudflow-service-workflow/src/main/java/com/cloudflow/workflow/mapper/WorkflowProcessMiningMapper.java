package com.cloudflow.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface WorkflowProcessMiningMapper {

    List<TaskTraceRow> selectTaskTraceForMining(
            @Param("tenantId") Long tenantId,
            @Param("processKey") String processKey,
            @Param("sinceTime") LocalDateTime sinceTime,
            @Param("limit") int limit);

    List<InstanceCycleRow> selectInstanceCyclesForMining(
            @Param("tenantId") Long tenantId,
            @Param("processKey") String processKey,
            @Param("sinceTime") LocalDateTime sinceTime,
            @Param("limit") int limit);

    record TaskTraceRow(
            String instanceId,
            String processKey,
            String nodeKey,
            String nodeName,
            String status,
            Long waitMs,
            Long handleMs,
            Integer isTimeout,
            LocalDateTime createTime,
            LocalDateTime completeTime) {
    }

    record InstanceCycleRow(
            String instanceId,
            String processKey,
            String status,
            Long durationMs) {
    }
}
