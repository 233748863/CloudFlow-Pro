package com.cloudflow.crm.mapper;

import com.cloudflow.common.event.commission.CommissionEvents;
import com.cloudflow.common.event.outbox.OutboxEvent;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerCrmCommissionMapper {

    CommissionEvents.Fact selectCommissionSource(@Param("tenantId") Long tenantId,
                                                 @Param("allocationId") Long allocationId);

    List<Long> selectCommissionRefunds(@Param("tenantId") Long tenantId,
                                       @Param("allocationId") Long allocationId);

    List<OutboxEvent> selectCommissionRequestsByEmployee(@Param("tenantId") Long tenantId,
                                                         @Param("employeeId") Long employeeId);

    List<OutboxEvent> selectCommissionRequestsByAllocation(@Param("tenantId") Long tenantId,
                                                           @Param("aggregateType") String aggregateType,
                                                           @Param("aggregateId") Long aggregateId,
                                                           @Param("eventType") String eventType);
}
