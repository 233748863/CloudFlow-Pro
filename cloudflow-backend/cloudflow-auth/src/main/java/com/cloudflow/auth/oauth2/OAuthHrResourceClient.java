package com.cloudflow.auth.oauth2;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.oauth2.OAuthResources;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "cloudflow-service-hr", contextId = "oauthHrResources", path = "/inner/hr/oauth2", configuration = OAuthResourceFeignConfiguration.class)
public interface OAuthHrResourceClient {

    @PostMapping("/employees/query")
    R<PageResult<OAuthResources.EmployeeDirectoryItem>> queryEmployees(@RequestBody OAuthResources.EmployeeQuery request);
}
