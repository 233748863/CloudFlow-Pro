package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfCountersignTask;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 会签任务 Mapper（100% SQL 位于 WfCountersignTaskMapper.xml）。
 */
@Mapper
public interface WfCountersignTaskMapper extends BaseMapper<WfCountersignTask> {

    WfCountersignTask selectForUpdate(@Param("tenantId") Long tenantId,
                                      @Param("countersignId") String countersignId);

    List<WfCountersignTask> selectByInstance(@Param("instanceId") String instanceId);

    WfCountersignTask selectLatestByInstanceAndNode(@Param("instanceId") String instanceId,
                                                    @Param("nodeKey") String nodeKey);

    WfCountersignTask selectVotingByInstanceAndNode(@Param("instanceId") String instanceId,
                                                    @Param("nodeKey") String nodeKey);

    int finishVotingByInstance(@Param("tenantId") Long tenantId,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("completeTime") LocalDateTime completeTime);
}
