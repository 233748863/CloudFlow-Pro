package com.cloudflow.hr.mapper;

import org.apache.ibatis.annotations.Param;

public interface HrSettlementApprovalMapper {
    Long selectPendingSettlementByInstance(@Param("tenantId") Long tenantId,
                                           @Param("instanceId") String instanceId,
                                           @Param("nodeKey") String nodeKey);
    Long employeeUser(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId);
}
