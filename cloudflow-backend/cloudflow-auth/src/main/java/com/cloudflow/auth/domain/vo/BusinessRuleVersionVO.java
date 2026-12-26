package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 业务规则版本视图对象。
 */
@Data
public class BusinessRuleVersionVO {
    private Long id;
    private Long ruleId;
    private String ruleCode;
    private Integer versionNo;
    private BigDecimal thresholdValue;
    private String effect;
    private Integer enabled;
    private Integer priority;
    private String remark;
    private String status;
    private String publisherName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishedTime;
    private String snapshotJson;
    private String conditionExpression;
    private String createBy;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
