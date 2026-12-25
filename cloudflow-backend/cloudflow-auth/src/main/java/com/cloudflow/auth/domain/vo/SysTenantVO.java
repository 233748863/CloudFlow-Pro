package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户列表与详情聚合视图（单接口内含用户数、存储用量与套餐名，消灭二次 /statistics 请求）。
 */
@Data
public class SysTenantVO {
    private Long tenantId;
    private String tenantCode;
    private String tenantName;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String allowedEmailDomains;
    private String domain;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;
    private Integer userLimit;
    private Long activeUserCount;
    private Long storageLimit;
    private Long storageUsed;
    private Long packageId;
    private String packageName;
    private Integer packageVersion;
    private String packageOverride;
    private String effectiveMenuIds;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String remark;
}
