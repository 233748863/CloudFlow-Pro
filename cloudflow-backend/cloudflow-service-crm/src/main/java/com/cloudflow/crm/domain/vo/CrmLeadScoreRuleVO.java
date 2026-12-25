package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CrmLeadScoreRuleVO {
    private Long ruleId;
    private String ruleName;
    private String fieldName;
    private String operator;
    private String fieldValue;
    private String matchValue;
    private Integer score;
    private Integer scoreDelta;
    private Integer enabledFlag;
    private Integer sortNo;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
