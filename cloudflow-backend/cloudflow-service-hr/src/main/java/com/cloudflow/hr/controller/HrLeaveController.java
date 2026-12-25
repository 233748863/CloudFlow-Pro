package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrLeaveLedgerEntryRequest;
import com.cloudflow.hr.domain.dto.HrLeavePolicyAssignRequest;
import com.cloudflow.hr.domain.dto.HrLeaveQuotaPayload;
import com.cloudflow.hr.domain.dto.HrLeaveTypePayload;
import com.cloudflow.hr.domain.dto.HrTimeRequestPayload;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.dto.attendance.HrLeaveLedgerReverseRequest;
import com.cloudflow.hr.domain.dto.attendance.HrLeavePeriodPayload;
import com.cloudflow.hr.domain.dto.attendance.HrLeavePolicyDetailPayload;
import com.cloudflow.hr.domain.dto.attendance.HrLeavePolicyPayload;
import com.cloudflow.hr.domain.vo.attendance.HrEarnedLeaveScheduleVO;
import com.cloudflow.hr.domain.vo.attendance.HrFileAttachmentVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeaveLedgerVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePeriodVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePolicyAssignmentVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePolicyDetailVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePolicyVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeaveQuotaVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeaveTypeVO;
import com.cloudflow.hr.domain.vo.attendance.HrTimeRequestVO;
import com.cloudflow.hr.service.HrLeaveBusinessService;
import com.cloudflow.hr.service.HrLeaveConfigurationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期类型、假期周期政策、额度台账与请假申请统一控制器。
 */
@RestController
@RequestMapping("/attendance")
@RequiredArgsConstructor
public class HrLeaveController {

    private final HrLeaveConfigurationService configurationService;
    private final HrLeaveBusinessService leaveBusinessService;

    @GetMapping("/leave-types")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrLeaveTypeVO>> listLeaveTypes(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(leaveBusinessService.listLeaveTypes(query));
    }

    @SysLog("新增HR假期类型")
    @RepeatSubmit
    @PostMapping("/leave-types")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createLeaveType(@RequestBody HrLeaveTypePayload payload) {
        return R.ok(configurationService.saveType(null, payload));
    }

    @SysLog("修改假期类型规则")
    @RepeatSubmit
    @PutMapping("/leave-types/{id}")
    @SaCheckPermission("hr:leave:configure")
    public R<Long> updateLeaveType(@PathVariable Long id, @RequestBody HrLeaveTypePayload payload) {
        return R.ok(configurationService.saveType(id, payload));
    }

    @GetMapping("/leave-quotas")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrLeaveQuotaVO>> listLeaveQuotas(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(leaveBusinessService.listLeaveQuotas(query));
    }

    @SysLog("新增HR假期额度")
    @RepeatSubmit
    @PostMapping("/leave-quotas")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createLeaveQuota(@RequestBody HrLeaveQuotaPayload payload) {
        return R.ok(leaveBusinessService.createQuota(payload));
    }

    @SysLog("修改HR假期额度")
    @PutMapping("/leave-quotas/{id}")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> updateLeaveQuota(@PathVariable Long id, @RequestBody HrLeaveQuotaPayload payload) {
        leaveBusinessService.updateQuota(id, payload);
        return R.ok();
    }

    @GetMapping("/time-requests")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrTimeRequestVO>> listTimeRequests(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(leaveBusinessService.listTimeRequests(query));
    }

    @SysLog("新增HR时间申请")
    @RepeatSubmit
    @PostMapping("/time-requests")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createTimeRequest(@RequestBody HrTimeRequestPayload payload) {
        if (payload != null && (payload.getRequestType() == null || "LEAVE".equalsIgnoreCase(payload.getRequestType()))) {
            return R.ok(leaveBusinessService.submit(payload));
        }
        return R.ok(leaveBusinessService.createNonLeaveTimeRequest(payload));
    }

    @SysLog("修改HR时间申请")
    @PutMapping("/time-requests/{id}")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> updateTimeRequest(@PathVariable Long id, @RequestBody HrTimeRequestPayload payload) {
        leaveBusinessService.updateRequest(id, payload);
        return R.ok();
    }

    @SysLog("删除HR时间申请")
    @DeleteMapping("/time-requests/{id}")
    @SaCheckPermission("hr:attendance:remove")
    public R<Void> deleteTimeRequest(@PathVariable Long id) {
        leaveBusinessService.deleteRequest(id);
        return R.ok();
    }

    @SysLog("变更HR时间申请状态")
    @RepeatSubmit
    @PostMapping("/time-requests/{id}/{action}")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> changeTimeRequestStatus(@PathVariable Long id, @PathVariable String action) {
        leaveBusinessService.changeRequestStatus(id, action);
        return R.ok();
    }

    @GetMapping("/leave-days")
    @SaCheckPermission("hr:attendance:list")
    public R<BigDecimal> calculateLeaveDays(@RequestParam Long employeeId,
                                            @RequestParam Long leaveTypeId,
                                            @RequestParam String startTime,
                                            @RequestParam String endTime) {
        return R.ok(leaveBusinessService.calculate(employeeId, leaveTypeId,
                LocalDateTime.parse(startTime), LocalDateTime.parse(endTime)));
    }

    @GetMapping("/time-requests/{id}/files")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrFileAttachmentVO>> files(@PathVariable Long id) {
        return R.ok(leaveBusinessService.attachmentsVO(id));
    }

    @GetMapping("/time-requests/{id}/files/{fileId}")
    @SaCheckPermission("hr:attendance:list")
    public ResponseEntity<byte[]> download(@PathVariable Long id, @PathVariable Long fileId) {
        return leaveBusinessService.downloadAttachment(id, fileId);
    }

    @GetMapping("/leave/periods")
    @SaCheckPermission("hr:leave:list")
    public R<List<HrLeavePeriodVO>> listPeriods(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(configurationService.listPeriods(query));
    }

    @SysLog("新增假期周期")
    @RepeatSubmit
    @PostMapping("/leave/periods")
    @SaCheckPermission("hr:leave:configure")
    public R<Long> createPeriod(@RequestBody HrLeavePeriodPayload payload) {
        return R.ok(configurationService.savePeriod(null, payload));
    }

    @SysLog("修改假期周期")
    @PutMapping("/leave/periods/{id}")
    @SaCheckPermission("hr:leave:configure")
    public R<Long> updatePeriod(@PathVariable Long id, @RequestBody HrLeavePeriodPayload payload) {
        return R.ok(configurationService.savePeriod(id, payload));
    }

    @GetMapping("/leave/policies")
    @SaCheckPermission("hr:leave:list")
    public R<List<HrLeavePolicyVO>> listPolicies(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(configurationService.listPolicies(query));
    }

    @SysLog("新增假期政策")
    @RepeatSubmit
    @PostMapping("/leave/policies")
    @SaCheckPermission("hr:leave:configure")
    public R<Long> createPolicy(@RequestBody HrLeavePolicyPayload payload) {
        return R.ok(configurationService.savePolicy(null, payload));
    }

    @SysLog("修改假期政策")
    @PutMapping("/leave/policies/{id}")
    @SaCheckPermission("hr:leave:configure")
    public R<Long> updatePolicy(@PathVariable Long id, @RequestBody HrLeavePolicyPayload payload) {
        return R.ok(configurationService.savePolicy(id, payload));
    }

    @GetMapping("/leave/policy-details")
    @SaCheckPermission("hr:leave:list")
    public R<List<HrLeavePolicyDetailVO>> listPolicyDetails(@RequestParam(required = false) Long policyId) {
        return R.ok(configurationService.listPolicyDetails(policyId));
    }

    @SysLog("配置假期政策明细")
    @PutMapping("/leave/policies/{id}/details")
    @SaCheckPermission("hr:leave:configure")
    public R<Void> saveDetails(@PathVariable Long id, @RequestBody List<HrLeavePolicyDetailPayload> details) {
        configurationService.saveDetailsFromPayloads(id, details);
        return R.ok();
    }

    @GetMapping("/leave/policy-assignments")
    @SaCheckPermission("hr:leave:list")
    public R<List<HrLeavePolicyAssignmentVO>> listPolicyAssignments(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long policyId,
            @RequestParam(required = false) Long periodId) {
        return R.ok(configurationService.listPolicyAssignments(employeeId, policyId, periodId));
    }

    @GetMapping("/leave/earned-schedules")
    @SaCheckPermission("hr:leave:list")
    public R<List<HrEarnedLeaveScheduleVO>> listEarnedSchedules(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long leaveTypeId) {
        return R.ok(configurationService.listEarnedSchedules(employeeId, leaveTypeId));
    }

    @SysLog("批量分配假期政策")
    @RepeatSubmit
    @PostMapping("/leave/assignments")
    @SaCheckPermission("hr:leave:assign")
    public R<Integer> assign(@RequestBody HrLeavePolicyAssignRequest payload) {
        return R.ok(configurationService.assign(payload));
    }

    @GetMapping("/leave/ledger")
    @SaCheckPermission("hr:leave:list")
    public R<List<HrLeaveLedgerVO>> ledger(@RequestParam Long employeeId,
                                           @RequestParam Long leaveTypeId,
                                           @RequestParam(required = false) Long periodId) {
        return R.ok(leaveBusinessService.ledgerVO(employeeId, leaveTypeId, periodId));
    }

    @SysLog("追加假期台账")
    @RepeatSubmit
    @PostMapping("/leave/ledger")
    @SaCheckPermission("hr:leave:adjust")
    public R<Long> createEntry(@RequestBody HrLeaveLedgerEntryRequest payload) {
        return R.ok(leaveBusinessService.postLedger(payload));
    }

    @SysLog("冲正假期台账")
    @RepeatSubmit
    @PostMapping("/leave/ledger/{id}/reverse")
    @SaCheckPermission("hr:leave:adjust")
    public R<Long> reverse(@PathVariable Long id, @RequestBody HrLeaveLedgerReverseRequest payload) {
        return R.ok(leaveBusinessService.reverseLedger(id, payload == null ? null : payload.getReason()));
    }

    @SysLog("重算假期额度")
    @RepeatSubmit
    @PostMapping("/leave/recalculate")
    @SaCheckPermission("hr:leave:adjust")
    public R<Integer> recalculate(@RequestParam(required = false) Long employeeId,
                                  @RequestParam(required = false) Long leaveTypeId) {
        return R.ok(leaveBusinessService.recalculate(employeeId, leaveTypeId));
    }
}
