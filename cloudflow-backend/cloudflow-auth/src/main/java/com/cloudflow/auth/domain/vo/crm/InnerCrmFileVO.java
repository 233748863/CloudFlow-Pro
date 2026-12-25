package com.cloudflow.auth.domain.vo.crm;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 供 CRM 内部调用的文件元数据视图。
 */
@Data
public class InnerCrmFileVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fileId;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String storagePath;
    private String storageBucket;
    private String storageType;
    private String objectKey;
    private String fileHash;
    private String accessType;
    private String bizType;
    private String bizId;
    private String uploaderId;
    private Long portalOwnerId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
