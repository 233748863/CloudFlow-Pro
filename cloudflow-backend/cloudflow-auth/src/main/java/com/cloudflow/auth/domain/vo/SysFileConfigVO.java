package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件存储配置视图对象（永不暴露 secretKeyCipher）。
 */
@Data
public class SysFileConfigVO {
    private Long configId;
    private Long tenantId;
    private String configCode;
    private String configName;
    private String storageType;
    private Integer masterFlag;
    private String endpoint;
    private String region;
    private String bucket;
    private String accessKey;
    private String basePath;
    private String domain;
    private Long maxFileSize;
    private String allowedExtensions;
    private Integer signedUrlExpireSeconds;
    private String accessPolicy;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
