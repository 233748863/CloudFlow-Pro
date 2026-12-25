package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息模板视图对象。
 */
@Data
public class SysMessageTemplateVO {
    private Long templateId;
    private String templateCode;
    private String templateName;
    private String bizModule;
    private String channelType;
    private String messageCategory;
    private String titleTemplate;
    private String contentTemplate;
    private String linkUrlTemplate;
    private String paramsDeclare;
    private Integer forceSendFlag;
    private Integer dedupeWindowSec;
    private String status;
    private Integer version;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
