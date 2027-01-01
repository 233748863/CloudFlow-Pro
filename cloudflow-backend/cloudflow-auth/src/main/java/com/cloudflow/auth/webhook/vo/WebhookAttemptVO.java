package com.cloudflow.auth.webhook.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 出站 Webhook 单次尝试详情视图。
 */
@Data
public class WebhookAttemptVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long attemptId;
    private Long msgId;
    private Long endpointId;
    private Integer attemptNo;
    private String requestHeadersJson;
    private Integer responseStatus;
    private String responseBodySnippet;
    private String errorReason;
    private Long durationMs;
    private Boolean replayFlag;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime attemptTime;
}
