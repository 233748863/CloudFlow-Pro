package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 文件存储配置保存入参。
 */
@Data
public class SysFileConfigSaveDTO {
    private Long configId;
    @NotBlank(message = "配置编码不能为空")
    private String configCode;
    @NotBlank(message = "配置名称不能为空")
    private String configName;
    @NotBlank(message = "存储类型不能为空")
    private String storageType;
    private Integer masterFlag;
    private String endpoint;
    private String region;
    private String bucket;
    private String accessKey;
    private String secretKey;
    private String basePath;
    private String domain;
    private Long maxFileSize;
    private String allowedExtensions;
    private Integer signedUrlExpireSeconds;
    private String accessPolicy;
    private String status;
    private String remark;
    private Integer version;
}
