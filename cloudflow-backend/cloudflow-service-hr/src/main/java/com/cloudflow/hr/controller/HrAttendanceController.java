package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.job.model.JobResult;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrAttendanceAppealPayload;
import com.cloudflow.hr.domain.dto.HrAttendanceCheckinPayload;
import com.cloudflow.hr.domain.dto.HrAttendanceRecalcRequest;
import com.cloudflow.hr.domain.dto.HrAttendanceRecordPayload;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceAppealVO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceCheckinVO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceMonthlyVO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceRecalcResultVO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceRecordVO;
import com.cloudflow.hr.service.HrAttendanceBusinessService;
import com.cloudflow.hr.service.HrAttendanceRecordQueryService;
import com.cloudflow.hr.service.HrHAttendanceSummaryService;
import com.cloudflow.hr.service.HrRuleAsyncExecutor;
import com.cloudflow.hr.service.IHrAttendanceAppealService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * 日考勤记录、原始打卡、月度封账与考勤异常申诉统一控制器。
 */
@RestController
@RequestMapping("/attendance")
@RequiredArgsConstructor
public class HrAttendanceController {

    private final HrAttendanceRecordQueryService recordQueries;
    private final HrAttendanceBusinessService attendanceService;
    private final HrRuleAsyncExecutor asyncExecutor;
    private final HrHAttendanceSummaryService hSummary;
    private final IHrAttendanceAppealService appealService;

    @GetMapping("/records")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrAttendanceRecordVO>> listRecords(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(hSummary.records(recordQueries.list(query)));
    }

    @GetMapping("/records/page")
    @SaCheckPermission("hr:attendance:list")
    public R<PageResult<HrAttendanceRecordVO>> pageRecords(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        PageResult<HrAttendanceRecordVO> result = recordQueries.page(query);
        result.setItems(hSummary.records(result.getItems()));
        return R.ok(result);
    }

    @SysLog("新增HR考勤记录")
    @RepeatSubmit
    @PostMapping("/records")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> createRecord(@RequestBody HrAttendanceRecordPayload payload) {
        return R.ok(attendanceService.createManualRecord(payload));
    }

    @GetMapping("/checkins")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrAttendanceCheckinVO>> checkins(@RequestParam Long employeeId,
                                                   @RequestParam LocalDate from,
                                                   @RequestParam LocalDate to) {
        return R.ok(attendanceService.checkinsVO(employeeId, from, to));
    }

    @SysLog("录入原始考勤打卡")
    @RepeatSubmit
    @PostMapping("/checkins")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> checkin(@RequestBody HrAttendanceCheckinPayload payload) {
        return R.ok(attendanceService.checkin(payload));
    }

    @GetMapping("/records/calculate")
    @SaCheckPermission("hr:attendance:list")
    public R<HrAttendanceRecordVO> calculate(@RequestParam Long employeeId, @RequestParam LocalDate date) {
        return R.ok(attendanceService.calculateVO(employeeId, date));
    }

    @SysLog("范围重算考勤")
    @RepeatSubmit
    @PostMapping("/recalculate")
    @SaCheckPermission("hr:attendance:recalculate")
    public R<HrAttendanceRecalcResultVO> recalculate(@RequestBody HrAttendanceRecalcRequest payload) {
        return R.ok(attendanceService.requestRecalculationVO(payload));
    }

    @GetMapping("/tasks/{executeNo}")
    @SaCheckPermission("hr:attendance:recalculate")
    public R<JobResult> task(@PathVariable String executeNo) {
        return R.ok(asyncExecutor.status(executeNo));
    }

    @SysLog("人工调整日考勤")
    @RepeatSubmit
    @PutMapping("/records/{id}/adjust")
    @SaCheckPermission("hr:attendance:adjust")
    public R<Void> adjust(@PathVariable Long id, @RequestBody HrAttendanceRecordPayload payload) {
        attendanceService.adjust(id, payload);
        return R.ok();
    }

    @GetMapping("/monthly")
    @SaCheckPermission("hr:attendance:list")
    public R<List<HrAttendanceMonthlyVO>> listMonthly(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(hSummary.months(attendanceService.listMonthly(query)));
    }

    @SysLog("汇总月度考勤")
    @RepeatSubmit
    @PostMapping("/monthly/summarize")
    @SaCheckPermission("hr:attendance:recalculate")
    public R<HrAttendanceMonthlyVO> summarize(@RequestParam Long employeeId, @RequestParam YearMonth month) {
        return R.ok(attendanceService.summarizeMonthVO(employeeId, month, false));
    }

    @SysLog("确认月度考勤封账")
    @RepeatSubmit
    @PostMapping("/monthly/confirm")
    @SaCheckPermission("hr:attendance:confirm")
    public R<HrAttendanceMonthlyVO> confirm(@RequestParam Long employeeId, @RequestParam YearMonth month) {
        return R.ok(attendanceService.summarizeMonthVO(employeeId, month, true));
    }

    @GetMapping("/appeals")
    @SaCheckPermission("hr:attendance:list")
    public R<PageResult<HrAttendanceAppealVO>> listAppeals(@Validated @ModelAttribute HrAttendanceCommonQueryDTO query) {
        return R.ok(appealService.pageAppeals(query));
    }

    @GetMapping("/appeals/{id}")
    @SaCheckPermission("hr:attendance:list")
    public R<HrAttendanceAppealVO> getAppeal(@PathVariable Long id) {
        return R.ok(appealService.getDetail(id));
    }

    @SysLog("提交HR考勤异常申诉")
    @RepeatSubmit
    @PostMapping("/appeals")
    @SaCheckPermission("hr:attendance:add")
    public R<Long> submitAppeal(@RequestBody HrAttendanceAppealPayload payload) {
        return R.ok(appealService.submit(payload));
    }

    @SysLog("HR考勤申诉撤回")
    @RepeatSubmit
    @PostMapping("/appeals/{id}/cancel")
    @SaCheckPermission("hr:attendance:edit")
    public R<Void> cancelAppeal(@PathVariable Long id) {
        appealService.cancel(id);
        return R.ok();
    }
}
