package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrAttendanceRulePayload;
import com.cloudflow.hr.domain.dto.HrHRequests.ReasonVersionDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.ShiftDraftDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.ShiftRequestQuery;
import com.cloudflow.hr.domain.dto.HrHRequests.ShiftResponseDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.VersionDTO;
import com.cloudflow.hr.domain.dto.HrScheduleAssignmentPayload;
import com.cloudflow.hr.domain.dto.HrShiftPayload;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceRuleVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.ShiftInvitationVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.ShiftOptionsVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.ShiftPreviewVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.ShiftRequestDetailVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.ShiftRequestVO;
import com.cloudflow.hr.domain.vo.attendance.HrScheduleAssignmentVO;
import com.cloudflow.hr.domain.vo.attendance.HrShiftVO;
import com.cloudflow.hr.service.HrAttendanceBusinessService;
import com.cloudflow.hr.service.HrShiftRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 班次、考勤规则、排班指派与调换班申请统一控制器。
 */
@RestController
@RequestMapping("/attendance")
@RequiredArgsConstructor
public class HrShiftScheduleController {

    private final HrAttendanceBusinessService attendanceService;
    private final HrShiftRequestService shiftRequestService;

    @GetMapping("/shifts")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrShiftVO>> listShifts(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(attendanceService.listShifts(query));
    }

    @SysLog("新增HR班次")
    @RepeatSubmit
    @PostMapping("/shifts")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createShift(@RequestBody HrShiftPayload payload) {
        return R.ok(attendanceService.saveShift(null, payload));
    }

    @SysLog("修改HR班次")
    @RepeatSubmit
    @PutMapping("/shifts/{id}")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> updateShift(@PathVariable Long id, @RequestBody HrShiftPayload payload) {
        attendanceService.saveShift(id, payload);
        return R.ok();
    }

    @SysLog("删除HR班次")
    @RepeatSubmit
    @DeleteMapping("/shifts/{id}")
    @SaCheckPermission("hr:attendance:remove")
    public R<Void> deleteShift(@PathVariable Long id) {
        attendanceService.deleteConfiguration("shift", id);
        return R.ok();
    }

    @GetMapping("/rules")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrAttendanceRuleVO>> listRules(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(attendanceService.listRules(query));
    }

    @SysLog("新增HR考勤规则")
    @RepeatSubmit
    @PostMapping("/rules")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createRule(@RequestBody HrAttendanceRulePayload payload) {
        return R.ok(attendanceService.saveRule(null, payload));
    }

    @SysLog("修改HR考勤规则")
    @RepeatSubmit
    @PutMapping("/rules/{id}")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> updateRule(@PathVariable Long id, @RequestBody HrAttendanceRulePayload payload) {
        attendanceService.saveRule(id, payload);
        return R.ok();
    }

    @SysLog("删除HR考勤规则")
    @RepeatSubmit
    @DeleteMapping("/rules/{id}")
    @SaCheckPermission("hr:attendance:remove")
    public R<Void> deleteRule(@PathVariable Long id) {
        attendanceService.deleteConfiguration("rule", id);
        return R.ok();
    }

    @GetMapping("/schedules")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrScheduleAssignmentVO>> listSchedules(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(attendanceService.listSchedules(query));
    }

    @SysLog("新增HR排班")
    @RepeatSubmit
    @PostMapping("/schedules")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createSchedule(@RequestBody HrScheduleAssignmentPayload payload) {
        return R.ok(attendanceService.saveSchedule(null, payload));
    }

    @SysLog("修改HR排班")
    @RepeatSubmit
    @PutMapping("/schedules/{id}")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> updateSchedule(@PathVariable Long id, @RequestBody HrScheduleAssignmentPayload payload) {
        attendanceService.saveSchedule(id, payload);
        return R.ok();
    }

    @SysLog("删除HR排班")
    @RepeatSubmit
    @DeleteMapping("/schedules/{id}")
    @SaCheckPermission("hr:attendance:remove")
    public R<Void> deleteSchedule(@PathVariable Long id) {
        attendanceService.deleteConfiguration("schedule", id);
        return R.ok();
    }

    @GetMapping("/shift-requests/mine")
    @SaCheckPermission("hr:shift-request:mine")
    public R<PageResult<ShiftRequestVO>> mineShiftRequests(@Valid @ModelAttribute ShiftRequestQuery query) {
        return R.ok(shiftRequestService.list(query, true));
    }

    @GetMapping("/shift-requests")
    @SaCheckPermission("hr:shift-request:list")
    public R<PageResult<ShiftRequestVO>> listShiftRequests(@Valid @ModelAttribute ShiftRequestQuery query) {
        return R.ok(shiftRequestService.list(query, false));
    }

    @GetMapping("/shift-requests/{id}")
    @SaCheckPermission(value = {"hr:shift-request:mine", "hr:shift-request:list"}, mode = SaMode.OR)
    public R<ShiftRequestDetailVO> detailShiftRequest(@PathVariable Long id) {
        return R.ok(shiftRequestService.detail(id));
    }

    @GetMapping("/shift-requests/invitations")
    @SaCheckPermission("hr:shift-request:respond")
    public R<PageResult<ShiftInvitationVO>> invitations(@Valid @ModelAttribute ShiftRequestQuery query) {
        return R.ok(shiftRequestService.invitations(query));
    }

    @GetMapping("/shift-requests/invitations/{id}")
    @SaCheckPermission("hr:shift-request:respond")
    public R<ShiftInvitationVO> invitation(@PathVariable Long id) {
        return R.ok(shiftRequestService.invitation(id));
    }

    @GetMapping("/shift-requests/options")
    @SaCheckPermission("hr:shift-request:apply")
    public R<ShiftOptionsVO> shiftOptions(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate attendanceDate) {
        return R.ok(shiftRequestService.options(attendanceDate));
    }

    @PostMapping("/shift-requests/preview")
    @RepeatSubmit.Disabled
    @SysLog(value = "预览调班方案", logParams = false)
    @SaCheckPermission("hr:shift-request:apply")
    public R<ShiftPreviewVO> previewShiftRequest(@RequestBody @Valid ShiftDraftDTO input) {
        return R.ok(shiftRequestService.preview(input));
    }

    @PostMapping("/shift-requests")
    @RepeatSubmit.Disabled
    @SysLog(value = "创建调班草稿", logParams = false)
    @SaCheckPermission("hr:shift-request:apply")
    public R<ShiftRequestDetailVO> createShiftRequest(@RequestHeader("Idempotency-Key") String key,
                                                      @RequestBody @Valid ShiftDraftDTO input) {
        return R.ok(shiftRequestService.create(input, key));
    }

    @PutMapping("/shift-requests/{id}")
    @RepeatSubmit
    @SysLog(value = "修改调班草稿", logParams = false)
    @SaCheckPermission("hr:shift-request:apply")
    public R<ShiftRequestDetailVO> updateShiftRequest(@PathVariable Long id,
                                                      @RequestBody @Valid ShiftDraftDTO input) {
        return R.ok(shiftRequestService.update(id, input));
    }

    @DeleteMapping("/shift-requests/{id}")
    @RepeatSubmit
    @SysLog(value = "删除调班草稿", logParams = false)
    @SaCheckPermission("hr:shift-request:apply")
    public R<Void> deleteShiftRequest(@PathVariable Long id, @RequestParam Integer version) {
        shiftRequestService.delete(id, version);
        return R.ok();
    }

    @PostMapping("/shift-requests/{id}/submit")
    @RepeatSubmit
    @SysLog(value = "提交调班申请", logParams = false)
    @SaCheckPermission("hr:shift-request:apply")
    public R<ShiftRequestDetailVO> submitShiftRequest(@PathVariable Long id, @RequestBody @Valid VersionDTO input) {
        return R.ok(shiftRequestService.submit(id, input));
    }

    @PostMapping("/shift-requests/{id}/respond")
    @RepeatSubmit
    @SysLog(value = "回应换班邀请", logParams = false)
    @SaCheckPermission("hr:shift-request:respond")
    public R<ShiftInvitationVO> respondShiftRequest(@PathVariable Long id,
                                                    @RequestBody @Valid ShiftResponseDTO input) {
        return R.ok(shiftRequestService.respond(id, input));
    }

    @PostMapping("/shift-requests/{id}/cancel")
    @RepeatSubmit
    @SysLog(value = "撤回调班申请", logParams = false)
    @SaCheckPermission("hr:shift-request:cancel")
    public R<ShiftRequestDetailVO> cancelShiftRequest(@PathVariable Long id,
                                                      @RequestBody @Valid ReasonVersionDTO input) {
        return R.ok(shiftRequestService.cancel(id, input));
    }

    @PostMapping("/shift-requests/{id}/application/retry")
    @RepeatSubmit
    @SysLog(value = "重试调班应用", logParams = false)
    @SaCheckPermission("hr:shift-request:retry")
    public R<ShiftRequestDetailVO> retryShiftRequest(@PathVariable Long id,
                                                     @RequestBody @Valid ReasonVersionDTO input) {
        return R.ok(shiftRequestService.retry(id, input));
    }
}
