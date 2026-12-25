package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 打印模板视图对象。
 */
@Data
public class SysPrintTemplateVO {
    private Long templateId;
    private String templateCode;
    private String templateName;
    private String bizType;
    private String templateFormat;
    private String outputFormat;
    private String templateContent;
    private String templateFileUrl;
    private String paperSize;
    private String orientation;
    private BigDecimal paperWidthMm;
    private BigDecimal paperHeightMm;
    private BigDecimal marginTop;
    private BigDecimal marginBottom;
    private BigDecimal marginLeft;
    private BigDecimal marginRight;
    private String variablesDeclare;
    private Integer defaultFlag;
    private Integer version;
    private String status;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
