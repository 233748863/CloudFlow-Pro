package com.cloudflow.auth.webhook.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.automation.service.AutomationRuleService;
import com.cloudflow.auth.automation.vo.DomainEventCatalogVO;
import com.cloudflow.auth.webhook.dto.WebhookEndpointSaveDTO;
import com.cloudflow.auth.webhook.dto.WebhookEndpointStatusDTO;
import com.cloudflow.auth.webhook.dto.WebhookReplayWindowDTO;
import com.cloudflow.auth.webhook.dto.WebhookSecretRotateDTO;
import com.cloudflow.auth.webhook.dto.WebhookTestPushDTO;
import com.cloudflow.auth.webhook.service.WebhookManagementService;
import com.cloudflow.auth.webhook.vo.WebhookAttemptVO;
import com.cloudflow.auth.webhook.vo.WebhookEndpointCreateVO;
import com.cloudflow.auth.webhook.vo.WebhookEndpointVO;
import com.cloudflow.auth.webhook.vo.WebhookMessageVO;
import com.cloudflow.auth.webhook.vo.WebhookReplayResultVO;
import com.cloudflow.auth.webhook.vo.WebhookSecretRotateVO;
import com.cloudflow.auth.webhook.vo.WebhookTestPushVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 企业级出站 Webhook 开放交付平台管理控制器（V2-SYS-02）。
 */
@RestController
@RequestMapping("/system/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookManagementService webhookManagementService;
    private final AutomationRuleService automationRuleService;

    @GetMapping("/events/catalog")
    @SaCheckPermission("system:webhook:list")
    public R<List<DomainEventCatalogVO>> listSubscribableEvents(
            @RequestParam(required = false) String module) {
        return R.ok(automationRuleService.listEventCatalog(module, null, Boolean.TRUE));
    }

    @GetMapping("/endpoints")
    @SaCheckPermission("system:webhook:list")
    public R<List<WebhookEndpointVO>> listEndpoints(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        return R.ok(webhookManagementService.listEndpoints(keyword, status));
    }

    @GetMapping("/endpoints/{endpointId}")
    @SaCheckPermission("system:webhook:list")
    public R<WebhookEndpointVO> getEndpoint(@PathVariable Long endpointId) {
        return R.ok(webhookManagementService.getEndpoint(endpointId));
    }

    @PostMapping("/endpoints")
    @SaCheckPermission("system:webhook:manage")
    @RepeatSubmit
    @SysLog("新增出站Webhook端点")
    public R<WebhookEndpointCreateVO> createEndpoint(@Valid @RequestBody WebhookEndpointSaveDTO dto) {
        return R.ok(webhookManagementService.createEndpoint(dto));
    }

    @PutMapping("/endpoints/{endpointId}")
    @SaCheckPermission("system:webhook:manage")
    @RepeatSubmit
    @SysLog("修改出站Webhook端点")
    public R<WebhookEndpointVO> updateEndpoint(
            @PathVariable Long endpointId,
            @Valid @RequestBody WebhookEndpointSaveDTO dto) {
        return R.ok(webhookManagementService.updateEndpoint(endpointId, dto));
    }

    @PutMapping("/endpoints/{endpointId}/status")
    @SaCheckPermission("system:webhook:manage")
    @RepeatSubmit
    @SysLog("切换出站Webhook端点状态")
    public R<WebhookEndpointVO> changeEndpointStatus(
            @PathVariable Long endpointId,
            @Valid @RequestBody WebhookEndpointStatusDTO dto) {
        if ("DISABLED".equalsIgnoreCase(dto.getStatus())) {
            return R.ok(webhookManagementService.disableEndpoint(endpointId, dto.getVersion()));
        }
        return R.ok(webhookManagementService.changeEndpointStatus(endpointId, dto));
    }

    @DeleteMapping("/endpoints/{endpointId}")
    @SaCheckPermission("system:webhook:manage")
    @SysLog("删除出站Webhook端点")
    public R<Void> deleteEndpoint(@PathVariable Long endpointId) {
        webhookManagementService.deleteEndpoint(endpointId);
        return R.ok();
    }

    @PostMapping("/endpoints/{endpointId}/rotate-secret")
    @SaCheckPermission("system:webhook:secret")
    @RepeatSubmit
    @SysLog(value = "轮换出站Webhook签名密钥", logParams = false)
    public R<WebhookSecretRotateVO> rotateSecret(
            @PathVariable Long endpointId,
            @Valid @RequestBody(required = false) WebhookSecretRotateDTO dto) {
        return R.ok(webhookManagementService.rotateSecret(endpointId, dto));
    }

    @PostMapping("/endpoints/{endpointId}/test")
    @SaCheckPermission("system:webhook:manage")
    @RepeatSubmit.Disabled
    @SysLog("发送出站Webhook测试事件")
    public R<WebhookTestPushVO> sendTestEvent(
            @PathVariable Long endpointId,
            @Valid @RequestBody(required = false) WebhookTestPushDTO dto) {
        return R.ok(webhookManagementService.sendTestEvent(endpointId, dto));
    }

    @GetMapping("/messages")
    @SaCheckPermission("system:webhook:list")
    public R<PageResult<WebhookMessageVO>> listMessages(
            @RequestParam(required = false) Long endpointId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String status,
            PageQuery pageQuery) {
        return R.ok(webhookManagementService.listMessages(endpointId, eventType, status, pageQuery));
    }

    @GetMapping("/messages/{msgId}/attempts")
    @SaCheckPermission("system:webhook:list")
    public R<List<WebhookAttemptVO>> listAttempts(@PathVariable Long msgId) {
        return R.ok(webhookManagementService.listAttempts(msgId));
    }

    @PostMapping("/messages/{msgId}/replay")
    @SaCheckPermission("system:webhook:replay")
    @RepeatSubmit
    @SysLog("单条重放出站Webhook消息")
    public R<WebhookAttemptVO> replayMessage(@PathVariable Long msgId) {
        return R.ok(webhookManagementService.replaySingleMessage(msgId));
    }

    @PostMapping("/endpoints/{endpointId}/replay-window")
    @SaCheckPermission("system:webhook:replay")
    @RepeatSubmit
    @SysLog("按时间窗批量重放出站Webhook消息")
    public R<WebhookReplayResultVO> replayWindow(
            @PathVariable Long endpointId,
            @Valid @RequestBody WebhookReplayWindowDTO dto) {
        return R.ok(webhookManagementService.replayByWindow(endpointId, dto));
    }
}
