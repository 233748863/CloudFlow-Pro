package com.cloudflow.auth.webhook.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 出站 Webhook 投递消息台账视图。
 */
@Data
public class WebhookMessageVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long msgId;
    private String webhookUid;
    private Long endpointId;
    private String endpointName;
    private String eventType;
    private String eventId;
    private String payloadJson;
    private Integer attemptCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextRetryTime;
    private String status;
    private Integer lastHttpStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deliveredTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
