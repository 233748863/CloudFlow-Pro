package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件列表与上传响应视图对象。
 */
@Data
public class SysFileVO {
    private Long fileId;
    private Long tenantId;
    private String fileName;
    private String filePath;
    private String url;
    private String storageType;
    private Long configId;
    private String fileHash;
    private String bucket;
    private String objectKey;
    private String accessType;
    private String bizType;
    private String bizId;
    private Integer refCount;
    private Long fileSize;
    private String fileType;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String remark;
}
