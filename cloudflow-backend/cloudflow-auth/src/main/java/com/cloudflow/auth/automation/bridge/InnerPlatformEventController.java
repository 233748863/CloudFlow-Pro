package com.cloudflow.auth.automation.bridge;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantBroker;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部领域事件直连分发入口，供业务微服务显式投递标准领域事件到自动化引擎与出站 Webhook。
 */
@RestController
@RequestMapping("/inner/auth/events")
@RequiredArgsConstructor
public class InnerPlatformEventController {

    private final PlatformDomainEventBridgeConsumer bridgeConsumer;

    public record DomainEventDispatchRequest(Long tenantId, String eventType, String eventId, String payloadJson) {
    }

    @PostMapping("/dispatch")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = {"cloudflow-service-oa", "cloudflow-service-crm", "cloudflow-service-hr", "cloudflow-service-workflow"})
    public R<PlatformDomainEventBridgeConsumer.DispatchSummary> dispatch(@RequestBody DomainEventDispatchRequest req) {
        if (req == null || req.tenantId() == null || req.tenantId() <= 0 || req.eventType() == null || req.eventType().isBlank()) {
            return R.fail("缺少有效的 tenantId 或 eventType");
        }
        PlatformDomainEventBridgeConsumer.DispatchSummary summary = TenantBroker.applyAs(
                req.tenantId(),
                tid -> bridgeConsumer.dispatch(tid, req.eventType(), req.eventId(), req.payloadJson()));
        return R.ok(summary);
    }
}
