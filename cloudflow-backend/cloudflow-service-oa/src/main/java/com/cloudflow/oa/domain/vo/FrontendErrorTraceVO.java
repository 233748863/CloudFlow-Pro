package com.cloudflow.oa.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class FrontendErrorTraceVO {
    private Long id;
    private String traceId;
    private String message;
    private String stack;
    private String componentStack;
    private String context;
    private String url;
    private String level;
    private String userName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
