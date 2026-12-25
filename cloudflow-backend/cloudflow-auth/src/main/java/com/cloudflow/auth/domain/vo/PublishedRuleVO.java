package com.cloudflow.auth.domain.vo;

import java.math.BigDecimal;

/**
 * 已发布业务规则策略快照视图（供 HR 借款规则等跨服务强校验场景使用）。
 */
public record PublishedRuleVO(
        Long ruleId,
        Long ruleTenantId,
        String ruleCode,
        Integer ruleVersion,
        BigDecimal value) {
}
