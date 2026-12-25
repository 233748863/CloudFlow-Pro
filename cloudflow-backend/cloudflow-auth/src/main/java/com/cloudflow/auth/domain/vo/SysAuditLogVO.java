package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysAuditLogVO {
    private Long auditId;
    private Long tenantId;
    private String bizModule;
    private String auditName;
    private String auditField;
    private String beforeVal;
    private String afterVal;
    private String beforeJson;
    private String afterJson;
    private String diffJson;
    private Integer highRisk;
    private String riskLevel;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
