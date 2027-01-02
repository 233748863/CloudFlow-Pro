package com.cloudflow.auth.automation.client;

import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import lombok.Data;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

/**
 * 自动化引擎调用流程引擎发起审批实例的内部 Feign 客户端。
 */
@FeignClient(name = "cloudflow-service-workflow", contextId = "autoWorkflowClient")
public interface AutoWorkflowClient {

    @PostMapping("/inner/workflow/process/start")
    R<ProcessStartResult> startProcess(
            @RequestHeader("X-Inner-Call") String innerCall,
            @RequestHeader("X-From-Service") String fromService,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestBody StartProcessPayload request);

    @Data
    class StartProcessPayload {
        private Long tenantId;
        private String processDefKey;
        private String businessKey;
        private Long startUserId;
        private String startUserName;
        private Map<String, Object> variables;
    }
}
