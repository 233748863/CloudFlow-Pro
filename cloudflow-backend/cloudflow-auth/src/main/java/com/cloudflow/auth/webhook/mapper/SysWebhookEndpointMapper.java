package com.cloudflow.auth.webhook.mapper;

import com.cloudflow.auth.webhook.entity.SysWebhookEndpoint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 出站 Webhook 订阅端点 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysWebhookEndpointMapper {

    List<SysWebhookEndpoint> selectByTenant(
            @Param("tenantId") Long tenantId,
            @Param("keyword") String keyword,
            @Param("status") String status);

    SysWebhookEndpoint selectById(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId);

    SysWebhookEndpoint selectByIdAnyTenant(@Param("endpointId") Long endpointId);

    List<SysWebhookEndpoint> selectActiveByTenant(@Param("tenantId") Long tenantId);

    int insertEndpoint(SysWebhookEndpoint endpoint);

    int updateEndpoint(SysWebhookEndpoint endpoint);

    int updateStatus(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("status") String status,
            @Param("version") Integer version,
            @Param("updateBy") String updateBy);

    int updateRotatedSecret(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("secretCipher") String secretCipher,
            @Param("previousSecretCipher") String previousSecretCipher,
            @Param("previousSecretExpireTime") LocalDateTime previousSecretExpireTime,
            @Param("updateBy") String updateBy);

    int recordDeliverySuccess(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId);

    int recordDeliveryFailure(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("consecutiveFailCount") Integer consecutiveFailCount,
            @Param("firstFailTime") LocalDateTime firstFailTime,
            @Param("status") String status);

    int clearExpiredPreviousSecrets(@Param("now") LocalDateTime now);

    int softDelete(
            @Param("tenantId") Long tenantId,
            @Param("endpointId") Long endpointId,
            @Param("updateBy") String updateBy);
}
