package com.cloudflow.crm.mapper;

import com.cloudflow.common.event.outbox.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmOutboxEventMapper {

    OutboxEvent selectByTenantAndEventId(@Param("tenantId") Long tenantId,
                                         @Param("eventId") String eventId);
}
