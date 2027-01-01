package com.cloudflow.auth.webhook.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * Webhook 重放操作结果视图。
 */
@Data
public class WebhookReplayResultVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long endpointId;
    private Integer replayedCount;
    private Integer skippedCount;
    private String message;
}
