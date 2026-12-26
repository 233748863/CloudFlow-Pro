package com.cloudflow.workflow.service.remote;

import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.vo.RemoteReferenceModels;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-hr", path = "/inner/hr/reference", contextId = "workflowHrReference")
public interface RemoteHrReferenceClient {

    @GetMapping("/employees")
    R<List<RemoteReferenceModels.HrEmployeeRefVO>> listEmployees(@RequestHeader(SecurityConstants.TENANT_ID_HEADER) Long tenantIdHeader,
                                                                 @RequestParam("tenantId") Long tenantId,
                                                                 @RequestParam("onlyActive") boolean onlyActive,
                                                                 @RequestParam(value = "employeeId", required = false) Long employeeId);

    @GetMapping("/positions")
    R<List<RemoteReferenceModels.HrPositionRefVO>> listPositions(@RequestHeader(SecurityConstants.TENANT_ID_HEADER) Long tenantIdHeader,
                                                                 @RequestParam("tenantId") Long tenantId,
                                                                 @RequestParam("onlyActive") boolean onlyActive,
                                                                 @RequestParam(value = "positionId", required = false) Long positionId);
}
