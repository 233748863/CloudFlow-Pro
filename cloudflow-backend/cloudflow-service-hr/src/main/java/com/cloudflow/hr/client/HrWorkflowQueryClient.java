package com.cloudflow.hr.client;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-workflow", path = "/inner/workflow/query", contextId = "hrWorkflowQueryClient")
public interface HrWorkflowQueryClient {

    @GetMapping("/definition/latest")
    R<HrRemoteModels.WfDefinitionVO> latestDefinition(@RequestParam("tenantId") Long tenantId,
                                                      @RequestParam("processKey") String processKey);

    @PostMapping("/instance")
    R<HrRemoteModels.WfInstanceVO> getInstance(@RequestBody HrRemoteModels.WfInstanceCheckReq req);

    @PostMapping("/decision/matches")
    R<Boolean> decisionMatches(@RequestBody HrRemoteModels.WfDecisionCheckReq req);

    @PostMapping("/task/business")
    R<HrRemoteModels.WfTaskBusinessVO> findTaskBusiness(@RequestBody HrRemoteModels.WfTaskBusinessReq req);
}
