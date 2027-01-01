package com.cloudflow.auth.automation.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 外部入站 Webhook 触发自动化受理回执。
 */
@Data
public class AutoInboundAcceptVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Boolean accepted;
    private Long runId;
    private String traceId;
    private String status;
    private String message;
}
