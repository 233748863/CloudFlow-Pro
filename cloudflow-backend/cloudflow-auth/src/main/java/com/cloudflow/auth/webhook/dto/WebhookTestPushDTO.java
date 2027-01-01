package com.cloudflow.auth.webhook.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 发送出站 Webhook 测试事件入参。
 */
@Data
public class WebhookTestPushDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Size(max = 96, message = "事件编码长度不能超过96个字符")
    private String eventType;

    @Size(max = 8192, message = "测试载荷 JSON 不能超过8192个字符")
    private String samplePayloadJson;
}
