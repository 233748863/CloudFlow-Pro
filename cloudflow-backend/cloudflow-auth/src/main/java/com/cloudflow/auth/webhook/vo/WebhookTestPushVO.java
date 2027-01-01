package com.cloudflow.auth.webhook.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 发送出站 Webhook 测试事件即时回显结果（含多语言验签参考片段）。
 */
@Data
public class WebhookTestPushVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long endpointId;
    private String eventType;
    private String webhookId;
    private Long timestamp;
    private String signatureHeader;
    private Boolean success;
    private Integer httpStatus;
    private Long durationMs;
    private String responseSnippet;
    private String errorReason;
    private String payloadJson;
    private String javaVerifySnippet;
    private String nodeVerifySnippet;
    private String pythonVerifySnippet;
}
