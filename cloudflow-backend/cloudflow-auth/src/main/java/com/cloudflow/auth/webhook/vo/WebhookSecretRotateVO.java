package com.cloudflow.auth.webhook.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 双密钥平滑轮换回执（一次性展示新密钥与旧密钥宽限到期时间）。
 */
@Data
public class WebhookSecretRotateVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long endpointId;
    private String plainSecret;
    private String secretMasked;
    private Integer graceHours;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime previousSecretExpireTime;
}
