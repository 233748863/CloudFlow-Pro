package com.cloudflow.hr.controller;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.hr.domain.vo.InnerOaHrQueryModels;
import com.cloudflow.hr.mapper.InnerOaHrQueryMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HR 内部只读查询接口，供 OA 服务核验员工、职级、借款付款来源与离职结算付款来源，消除跨库直查 hr_* 表。
 */
@RestController
@RequestMapping("/inner/hr/oa-query")
@RequiredArgsConstructor
public class InnerOaHrQueryController {

    private static final String ALLOWED_CALLERS =
            "${cloudflow.security.inner.hr.oa-query-callers:cloudflow-service-oa,cloudflow-service-crm}";

    private final InnerOaHrQueryMapper queryMapper;

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/position-levels")
    public R<List<String>> applicantPositionLevels(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                   @RequestParam("userId") Long userId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectApplicantPositionLevels(resolvedTenant, userId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/employees")
    public R<List<InnerOaHrQueryModels.EmployeeRefVO>> activeEmployees(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "employeeId", required = false) Long employeeId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectActiveEmployees(resolvedTenant, userId, employeeId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/employees/{employeeId}/record")
    public R<InnerOaHrQueryModels.EmployeeRefVO> employeeRecord(
            @PathVariable("employeeId") Long employeeId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectEmployeeRecord(resolvedTenant, employeeId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/employees/link-count")
    public R<Long> employeeLinkCount(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                     @RequestParam("userId") Long userId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.countEmployeeLinksByUser(resolvedTenant, userId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/job-levels")
    public R<List<InnerOaHrQueryModels.JobLevelRefVO>> jobLevels(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "id", required = false) Long id) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectJobLevels(resolvedTenant, id));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/advances/{advanceId}/employee")
    public R<Long> advanceEmployee(@PathVariable("advanceId") Long advanceId,
                                   @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectAdvanceEmployeeId(resolvedTenant, advanceId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/advances/{advanceId}/payment-source")
    public R<InnerOaHrQueryModels.AdvancePaymentSourceVO> advancePaymentSource(
            @PathVariable("advanceId") Long advanceId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectAdvancePaymentSource(resolvedTenant, advanceId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/callback-effect")
    public R<Boolean> hasCallbackEffect(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                        @RequestParam("businessType") String businessType,
                                        @RequestParam("businessId") Long businessId,
                                        @RequestParam("instanceId") String instanceId,
                                        @RequestParam("effectKey") String effectKey) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.countCallbackSideEffect(resolvedTenant, businessType, businessId, instanceId, effectKey) > 0);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/employees/{employeeId}/fundable")
    public R<Boolean> isEmployeeFundable(@PathVariable("employeeId") Long employeeId,
                                         @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.countFundableEmployee(resolvedTenant, employeeId) > 0);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/settlements/{settlementId}/employee")
    public R<Long> settlementEmployee(@PathVariable("settlementId") Long settlementId,
                                      @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectSettlementEmployeeId(resolvedTenant, settlementId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/settlements/{settlementId}/payment-source")
    public R<InnerOaHrQueryModels.SettlementPaymentSourceVO> settlementPaymentSource(
            @PathVariable("settlementId") Long settlementId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectSettlementPaymentSource(resolvedTenant, settlementId));
    }
}
