package com.cloudflow.auth.webhook.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 出站 Webhook 双密钥平滑轮换入参。
 */
@Data
public class WebhookSecretRotateDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 旧密钥宽限小时数，推荐 1 / 24 / 72 */
    @Min(value = 1, message = "旧密钥宽限期至少为1小时")
    @Max(value = 168, message = "旧密钥宽限期不能超过168小时")
    private Integer graceHours;

    @Size(max = 256, message = "轮换原因不能超过256个字符")
    private String reason;
}
