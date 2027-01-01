package com.cloudflow.auth.automation.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.auth.automation.service.AutomationRuleService;
import com.cloudflow.auth.automation.vo.AutoInboundAcceptVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外部入站 Webhook 自动化触发公开入口（强 HMAC-SHA256 验签 + IP 限流）。
 */
@RestController
@RequestMapping("/public/automation/inbound")
@RequiredArgsConstructor
public class AutomationInboundController {

    private final AutomationRuleService automationRuleService;

    @SaIgnore
    @PostMapping("/{ruleCode:[A-Za-z][A-Za-z0-9_-]{1,63}}")
    @RepeatSubmit.Disabled
    @RateLimiter(key = "automation:inbound", time = 60, count = 120, limitType = LimitType.IP)
    @SysLog(value = "接收外部入站事件触发自动化", logParams = false)
    public R<AutoInboundAcceptVO> receiveInboundEvent(
            @PathVariable String ruleCode,
            @RequestHeader(value = "webhook-id", required = false) String webhookId,
            @RequestHeader(value = "webhook-timestamp", required = false) String timestampHeader,
            @RequestHeader(value = "webhook-signature", required = false) String signatureHeader,
            @RequestBody(required = false) String rawBody) {
        return R.ok(automationRuleService.handleInboundWebhook(
                ruleCode, webhookId, timestampHeader, signatureHeader, rawBody));
    }
}
