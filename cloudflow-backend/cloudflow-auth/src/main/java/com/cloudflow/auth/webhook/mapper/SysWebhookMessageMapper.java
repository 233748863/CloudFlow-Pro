package com.cloudflow.auth.webhook.mapper;

import com.cloudflow.auth.webhook.entity.SysWebhookMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 出站 Webhook 投递消息 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysWebhookMessageMapper {

    int insertMessage(SysWebhookMessage message);

    SysWebhookMessage selectById(
            @Param("tenantId") Long tenantId,
            @Param("msgId") Long msgId);

    List<SysWebhookMessage> selectPage(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("eventType") String eventType,
            @Param("status") String status,
            @Param("offset") int offset,
            @Param("limit") int limit);

    long countPage(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("eventType") String eventType,
            @Param("status") String status);

    List<SysWebhookMessage> selectDueDeliveries(
            @Param("now") LocalDateTime now,
            @Param("limit") int limit);

    List<SysWebhookMessage> selectByReplayWindow(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<String> statuses,
            @Param("limit") int limit);

    int updateDeliveryState(
            @Param("tenantId") Long tenantId,
            @Param("msgId") Long msgId,
            @Param("attemptCount") Integer attemptCount,
            @Param("nextRetryTime") LocalDateTime nextRetryTime,
            @Param("status") String status,
            @Param("lastHttpStatus") Integer lastHttpStatus,
            @Param("deliveredTime") LocalDateTime deliveredTime,
            @Param("updateBy") String updateBy);
}
