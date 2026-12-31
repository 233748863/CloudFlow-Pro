package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfGatewayActivation;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfGatewayActivationMapper extends BaseMapper<WfGatewayActivation> {
    WfGatewayActivation selectWaitingByInstanceAndJoin(@Param("tenantId") Long tenantId,
                                                       @Param("instanceId") String instanceId,
                                                       @Param("joinNodeKey") String joinNodeKey);
    List<WfGatewayActivation> selectWaitingByInstance(@Param("tenantId") Long tenantId,
                                                      @Param("instanceId") String instanceId);
    int cancelByInstance(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);
    int deleteReleasedBefore(@Param("beforeTime") LocalDateTime beforeTime);
}
