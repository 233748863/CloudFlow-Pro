package com.cloudflow.auth.webhook.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 出站 Webhook 端点状态切换入参。
 */
@Data
public class WebhookEndpointStatusDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "目标状态不能为空")
    private String status;

    private Integer version;
}
