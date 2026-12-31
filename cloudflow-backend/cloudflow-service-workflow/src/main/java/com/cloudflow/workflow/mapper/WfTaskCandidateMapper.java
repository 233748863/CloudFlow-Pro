package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfTaskCandidate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTaskCandidateMapper extends BaseMapper<WfTaskCandidate> {
    List<WfTaskCandidate> selectByInstanceAndNode(@Param("tenantId") Long tenantId,
                                                  @Param("instanceId") String instanceId,
                                                  @Param("nodeKey") String nodeKey,
                                                  @Param("source") String source);
    int cancelPendingByUser(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
    int cancelPendingByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);
}
