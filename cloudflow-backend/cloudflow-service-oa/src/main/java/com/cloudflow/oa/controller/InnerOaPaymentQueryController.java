package com.cloudflow.oa.controller;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.domain.vo.InnerOaPaymentSourceVO;
import com.cloudflow.oa.mapper.InnerOaPaymentQueryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部付款单与付款事件核验接口，供 HR 服务核验借支/离职结算付款事实，消除跨库直查 biz_payment_request。
 */
@RestController
@RequestMapping("/inner/oa/payment/query")
@RequiredArgsConstructor
public class InnerOaPaymentQueryController {

    private final InnerOaPaymentQueryMapper queryMapper;

    @Inner(allowedServices = "cloudflow-service-hr")
    @GetMapping("/{paymentId}")
    public R<InnerOaPaymentSourceVO> getPaymentSource(@PathVariable("paymentId") Long paymentId,
                                                      @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectPaymentSource(resolvedTenant, paymentId));
    }

    @Inner(allowedServices = "cloudflow-service-hr")
    @GetMapping("/outbox-event")
    public R<String> getPaymentOutboxPayload(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                             @RequestParam("eventId") String eventId,
                                             @RequestParam("paymentId") Long paymentId,
                                             @RequestParam("eventType") String eventType) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectPaymentOutboxPayload(resolvedTenant, eventId, paymentId, eventType));
    }
}
