package com.cloudflow.auth.webhook.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 出站 Webhook 自定义请求头键值项。
 */
@Data
public class WebhookHeaderItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "请求头名称不能为空")
    @Size(max = 64, message = "请求头名称不能超过64个字符")
    private String key;

    @Size(max = 512, message = "请求头值不能超过512个字符")
    private String value;
}
