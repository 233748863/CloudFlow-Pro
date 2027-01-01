package com.cloudflow.auth.webhook.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 创建出站 Webhook 端点回执（一次性返回明文签名密钥供接收端保存）。
 */
@Data
public class WebhookEndpointCreateVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private WebhookEndpointVO endpoint;
    private String plainSecret;
}
