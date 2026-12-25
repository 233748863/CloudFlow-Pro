package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysOperationLogVO {
    private Long logId;
    private Long tenantId;
    private String traceId;
    private String serviceName;
    private String requestMethod;
    private String requestUrl;
    private Long durationMs;
    private Integer resultCode;
    private String clientIp;
    private Integer slowFlag;
    private String logType;
    private String title;
    private String serviceId;
    private String remoteAddr;
    private String userAgent;
    private String requestUri;
    private String method;
    private String params;
    private Long time;
    private String exception;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
