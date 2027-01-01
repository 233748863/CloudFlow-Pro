package com.cloudflow.auth.webhook.mapper;

import com.cloudflow.auth.webhook.entity.SysWebhookAttempt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 出站 Webhook 单次尝试日志 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysWebhookAttemptMapper {

    int insertAttempt(SysWebhookAttempt attempt);

    List<SysWebhookAttempt> selectByMessageId(
            @Param("tenantId") Long tenantId,
            @Param("msgId") Long msgId);
}
