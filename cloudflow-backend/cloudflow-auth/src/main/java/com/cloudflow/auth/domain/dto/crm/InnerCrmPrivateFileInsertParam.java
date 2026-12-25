package com.cloudflow.auth.domain.dto.crm;

import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 内部写入 sys_file 私有文件元数据时的持久化参数（承载自增主键回填）。
 */
@Data
public class InnerCrmPrivateFileInsertParam implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fileId;
    private Long tenantId;
    private String fileName;
    private String storagePath;
    private String url;
    private String storageType;
    private Long fileSize;
    private String fileType;
    private String createBy;
    private LocalDateTime createTime;
    private Integer deleted;
    private String remark;
    private String fileHash;
    private String storageBucket;
    private String objectKey;
    private String accessType;
    private String bizType;
    private String bizId;
    private Integer refCount;
}
