package com.cloudflow.hr.client;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-oa", path = "/inner/oa/payment/query", contextId = "hrOaPaymentQueryClient")
public interface HrOaPaymentQueryClient {

    @GetMapping("/{paymentId}")
    R<HrRemoteModels.OaPaymentSourceVO> getPaymentSource(@PathVariable("paymentId") Long paymentId,
                                                         @RequestParam("tenantId") Long tenantId);

    @GetMapping("/outbox-event")
    R<String> getPaymentOutboxPayload(@RequestParam("tenantId") Long tenantId,
                                      @RequestParam("eventId") String eventId,
                                      @RequestParam("paymentId") Long paymentId,
                                      @RequestParam("eventType") String eventType);
}
