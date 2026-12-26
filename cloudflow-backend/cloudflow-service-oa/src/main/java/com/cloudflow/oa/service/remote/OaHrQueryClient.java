package com.cloudflow.oa.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-hr", path = "/inner/hr/oa-query", contextId = "oaHrQueryClient")
public interface OaHrQueryClient {

    @GetMapping("/position-levels")
    R<List<String>> applicantPositionLevels(@RequestParam("tenantId") Long tenantId,
                                            @RequestParam("userId") Long userId);

    @GetMapping("/employees")
    R<List<OaRemoteModels.EmployeeRefVO>> activeEmployees(@RequestParam("tenantId") Long tenantId,
                                                          @RequestParam(value = "userId", required = false) Long userId,
                                                          @RequestParam(value = "employeeId", required = false) Long employeeId);

    @GetMapping("/employees/{employeeId}/record")
    R<OaRemoteModels.EmployeeRefVO> employeeRecord(@PathVariable("employeeId") Long employeeId,
                                                   @RequestParam("tenantId") Long tenantId);

    @GetMapping("/employees/link-count")
    R<Long> employeeLinkCount(@RequestParam("tenantId") Long tenantId,
                              @RequestParam("userId") Long userId);

    @GetMapping("/job-levels")
    R<List<OaRemoteModels.JobLevelRefVO>> jobLevels(@RequestParam("tenantId") Long tenantId,
                                                    @RequestParam(value = "id", required = false) Long id);

    @GetMapping("/advances/{advanceId}/employee")
    R<Long> advanceEmployee(@PathVariable("advanceId") Long advanceId,
                            @RequestParam("tenantId") Long tenantId);

    @GetMapping("/advances/{advanceId}/payment-source")
    R<OaRemoteModels.AdvancePaymentSourceVO> advancePaymentSource(@PathVariable("advanceId") Long advanceId,
                                                                  @RequestParam("tenantId") Long tenantId);

    @GetMapping("/callback-effect")
    R<Boolean> hasCallbackEffect(@RequestParam("tenantId") Long tenantId,
                                 @RequestParam("businessType") String businessType,
                                 @RequestParam("businessId") Long businessId,
                                 @RequestParam("instanceId") String instanceId,
                                 @RequestParam("effectKey") String effectKey);

    @GetMapping("/employees/{employeeId}/fundable")
    R<Boolean> isEmployeeFundable(@PathVariable("employeeId") Long employeeId,
                                  @RequestParam("tenantId") Long tenantId);

    @GetMapping("/settlements/{settlementId}/employee")
    R<Long> settlementEmployee(@PathVariable("settlementId") Long settlementId,
                               @RequestParam("tenantId") Long tenantId);

    @GetMapping("/settlements/{settlementId}/payment-source")
    R<OaRemoteModels.SettlementPaymentSourceVO> settlementPaymentSource(@PathVariable("settlementId") Long settlementId,
                                                                        @RequestParam("tenantId") Long tenantId);
}
