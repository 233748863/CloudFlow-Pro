package com.cloudflow.auth.webhook.vo;

import com.cloudflow.auth.webhook.dto.WebhookHeaderItemDTO;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 出站 Webhook 端点脱敏展示视图（绝不返回明文或密文密钥）。
 */
@Data
public class WebhookEndpointVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long endpointId;
    private String endpointName;
    private String description;
    private String targetUrl;
    private List<String> subscribedEvents;
    private List<WebhookHeaderItemDTO> customHeaders;
    private String secretMasked;
    private Boolean hasPreviousSecret;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime previousSecretExpireTime;
    private Integer timeoutMs;
    private Integer maxConcurrency;
    private Integer consecutiveFailCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstFailTime;
    private String status;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
