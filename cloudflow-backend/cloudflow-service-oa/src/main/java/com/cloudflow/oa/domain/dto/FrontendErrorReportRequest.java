package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.FrontendErrorLog;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 前端错误上报请求 DTO
 */
@Data
public class FrontendErrorReportRequest {

    private String traceId;
    private String message;
    private String stack;
    private String componentStack;
    private String context;
    private String url;
    private String userAgent;
    private String level;
    private Map<String, String> tags;
    private Map<String, Object> extra;

    @JsonAlias("timestamp")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private LocalDateTime clientTime;

    public FrontendErrorLog toEntity() {
        FrontendErrorLog entity = new FrontendErrorLog();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
