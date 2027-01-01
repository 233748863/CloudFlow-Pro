package com.cloudflow.auth.automation.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 创建自动化规则回执（INBOUND_WEBHOOK 类型首次创建一次性返回入站验签明文密钥）。
 */
@Data
public class AutoRuleCreateVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private AutoRuleVO rule;
    private String plainInboundSecret;
}
