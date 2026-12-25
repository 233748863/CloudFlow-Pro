package com.cloudflow.common.core.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 业务规则告警结构体（替代旧版通过篡改 R.msg 字符串传递业务提醒的做法）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RuleWarningVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 告警编码（如 OA_RULE_WARN / CRM_RULE_WARN） */
    private String code;

    /** 触发的业务规则编号或模块标识 */
    private String ruleCode;

    /** 告警级别（INFO / WARN / HIGH） */
    private String severity;

    /** 人类可读的业务告警说明 */
    private String message;

    public static RuleWarningVO warn(String code, String ruleCode, String message) {
        return new RuleWarningVO(code, ruleCode, "WARN", message);
    }
}
