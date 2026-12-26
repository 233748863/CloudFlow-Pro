package com.cloudflow.workflow.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.vo.RemoteReferenceModels;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-auth", path = "/inner/auth/reference", contextId = "workflowAuthReference")
public interface RemoteAuthReferenceClient {

    @GetMapping("/dict-data")
    R<List<RemoteReferenceModels.DictDataVO>> listDictData(@RequestParam("tenantId") Long tenantId,
                                                           @RequestParam("dictType") String dictType);

    @GetMapping("/posts")
    R<List<RemoteReferenceModels.PostVO>> listPosts(@RequestParam("tenantId") Long tenantId,
                                                    @RequestParam("onlyActive") boolean onlyActive,
                                                    @RequestParam(value = "postId", required = false) Long postId,
                                                    @RequestParam(value = "postIds", required = false) List<Long> postIds);
}
