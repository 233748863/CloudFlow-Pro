package com.cloudflow.auth.domain.dto;

import lombok.Data;

/**
 * 文件列表查询入参。
 */
@Data
public class SysFileQueryDTO {
    private String fileName;
    private String fileType;
    private String storageType;
    private String bizType;
}
