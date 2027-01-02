package com.cloudflow.auth.oauth2;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.oauth2.OAuthResources;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "cloudflow-service-oa", contextId = "oauthOaResources", path = "/inner/oa/oauth2", configuration = OAuthResourceFeignConfiguration.class)
public interface OAuthOaResourceClient {

    @PostMapping("/contracts/query")
    R<PageResult<OAuthResources.ContractSummary>> queryContracts(@RequestBody OAuthResources.ContractQuery request);

    @PostMapping("/expenses/create")
    R<OAuthResources.CreatedResource> createExpense(@RequestBody OAuthResources.ExpenseCreateRequest request);
}
