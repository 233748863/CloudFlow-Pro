package com.cloudflow.workflow.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.dto.directory.AuthDirectoryResolveReq;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 认证服务组织/用户/角色批量解析 Feign 客户端。
 */
@FeignClient(
        name = "cloudflow-auth",
        path = "/inner/auth/users",
        contextId = "workflowRemoteAuthClient"
)
public interface RemoteAuthClient {

    @PostMapping("/resolve")
    R<AuthDirectoryResolveVO> resolve(@RequestBody AuthDirectoryResolveReq request);
}
