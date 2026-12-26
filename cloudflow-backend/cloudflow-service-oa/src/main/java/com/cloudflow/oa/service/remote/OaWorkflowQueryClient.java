package com.cloudflow.oa.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-workflow", path = "/inner/workflow/query", contextId = "oaWorkflowQueryClient")
public interface OaWorkflowQueryClient {

    @PostMapping("/instance")
    R<OaRemoteModels.WfInstanceVO> getInstance(@RequestBody OaRemoteModels.WfInstanceCheckReq req);

    @PostMapping("/instances/batch")
    R<List<OaRemoteModels.WfInstanceVO>> batchInstances(@RequestParam("tenantId") Long tenantId,
                                                        @RequestBody List<String> instanceIds);

    @PostMapping("/decision/matches")
    R<Boolean> decisionMatches(@RequestBody OaRemoteModels.WfDecisionCheckReq req);
}
