package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import lombok.Data;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.LocalDateTime;
import java.util.List;

@FeignClient(
        name = "cloudflow-service-workflow",
        contextId = "crmRemoteWorkflowCrmClient"
)
public interface RemoteWorkflowCrmClient {

    @GetMapping("/inner/workflow/crm/definitions/by-key/{defKey}")
    R<DefinitionInfo> getLatestDefinitionByKey(@PathVariable("defKey") String defKey);

    @GetMapping("/inner/workflow/crm/definitions/{definitionId}")
    R<DefinitionInfo> getDefinition(@PathVariable("definitionId") String definitionId);

    @GetMapping("/inner/workflow/crm/instances/{instanceId}")
    R<InstanceInfo> getInstance(@PathVariable("instanceId") String instanceId);

    @GetMapping("/inner/workflow/crm/instances/{instanceId}/histories")
    R<List<HistoryInfo>> listHistories(@PathVariable("instanceId") String instanceId);

    @PostMapping("/inner/workflow/process/invalidate-by-business")
    R<Void> invalidateBusiness(@RequestBody BusinessInvalidateRequest request);

    @Data
    class BusinessInvalidateRequest {
        private Long tenantId;
        private String processInstanceId;
        private String businessType;
        private Long businessId;
        private String businessKey;
        private String reason;
    }

    @Data
    class DefinitionInfo {
        private String definitionId;
        private String processKey;
        private String processName;
        private Integer version;
        private String status;
        private String modelJson;
        private String formId;
        private Boolean latest;
        private Boolean archived;
    }

    @Data
    class InstanceInfo {
        private String instanceId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String title;
        private String processNo;
        private Long startUserId;
        private String startUserName;
        private String status;
        private String variables;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
    }

    @Data
    class HistoryInfo {
        private String historyId;
        private String taskId;
        private String instanceId;
        private String nodeKey;
        private String nodeName;
        private Long operatorId;
        private String operatorName;
        private Long onBehalfOfUserId;
        private String onBehalfOfUserName;
        private String action;
        private String taskType;
        private String comment;
        private Integer durationSeconds;
        private LocalDateTime createTime;
    }
}
