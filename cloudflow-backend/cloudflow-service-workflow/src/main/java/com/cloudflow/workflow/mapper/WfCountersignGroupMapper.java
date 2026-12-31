package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfCountersignGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfCountersignGroupMapper extends BaseMapper<WfCountersignGroup> {
    WfCountersignGroup selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("groupId") String groupId);
    WfCountersignGroup selectLatestByInstanceAndNode(@Param("tenantId") Long tenantId,
                                                     @Param("instanceId") String instanceId,
                                                     @Param("nodeKey") String nodeKey);
    int cancelVotingByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);
}
