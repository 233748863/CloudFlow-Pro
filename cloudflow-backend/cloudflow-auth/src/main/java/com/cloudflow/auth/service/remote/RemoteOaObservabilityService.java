package com.cloudflow.auth.service.remote;

import com.cloudflow.auth.domain.vo.ObservabilityModels;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-oa", path = "/inner/oa/observability", contextId = "oaObservability")
public interface RemoteOaObservabilityService {

    @GetMapping("/frontend-trace")
    R<PageResult<ObservabilityModels.FrontendEntry>> frontendTrace(@RequestParam("tenantId") Long tenantId,
                                                                   @RequestParam("traceId") String traceId,
                                                                   @RequestParam("pageNum") int pageNum,
                                                                   @RequestParam("pageSize") int pageSize);
}
