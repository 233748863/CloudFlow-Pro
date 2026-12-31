package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfGatewayBranchArrival;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfGatewayBranchArrivalMapper extends BaseMapper<WfGatewayBranchArrival> {
    int insertIgnore(@Param("item") WfGatewayBranchArrival item);
    int countByActivation(@Param("tenantId") Long tenantId, @Param("activationId") String activationId);
    int deleteBefore(@Param("beforeTime") LocalDateTime beforeTime);
}
