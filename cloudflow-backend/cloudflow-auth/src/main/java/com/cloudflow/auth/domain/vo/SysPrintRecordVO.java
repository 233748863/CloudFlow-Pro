package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 打印记录视图对象。
 */
@Data
public class SysPrintRecordVO {
    private Long recordId;
    private Long templateId;
    private String templateCode;
    private String bizType;
    private String bizId;
    private String outputFormat;
    private String fileUrl;
    private Long operatorId;
    private String operatorName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime printTime;
    private String ipAddress;
    private Long fileSize;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
