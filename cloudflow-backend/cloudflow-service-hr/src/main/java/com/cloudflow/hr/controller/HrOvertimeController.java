package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.excel.utils.ExcelUtil;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeDraftDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeHoursReviewDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimePayReviewDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeQuery;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeResolutionDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeTypeDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeTypeStatusDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.ReasonVersionDTO;
import com.cloudflow.hr.domain.dto.HrHRequests.VersionDTO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimeDetailVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimeExportVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimeListVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimeOptionsVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimePreviewVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimeSettlementVO;
import com.cloudflow.hr.domain.vo.attendance.HrHViews.OvertimeTypeVO;
import com.cloudflow.hr.service.HrOvertimeService;
import com.cloudflow.hr.service.HrOvertimeSettlementService;
import com.cloudflow.hr.service.HrOvertimeTypeService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

import java.util.List;

/**
 * 独立加班申请、核定核价结算与加班类型统一控制器。
 */
@RestController
@RequestMapping("/attendance")
@RequiredArgsConstructor
public class HrOvertimeController {

    private final HrOvertimeService service;
    private final HrOvertimeSettlementService settlement;
    private final HrOvertimeTypeService typeService;

    @GetMapping("/overtime-requests/mine")
    @SaCheckPermission("hr:overtime:mine")
    public R<PageResult<OvertimeListVO>> mine(@Valid @ModelAttribute OvertimeQuery query) {
        return R.ok(service.list(query, true));
    }

    @GetMapping("/overtime-requests")
    @SaCheckPermission("hr:overtime:list")
    public R<PageResult<OvertimeListVO>> list(@Valid @ModelAttribute OvertimeQuery query) {
        return R.ok(service.list(query, false));
    }

    @GetMapping("/overtime-requests/{id}")
    @SaCheckPermission(value = {"hr:overtime:mine", "hr:overtime:list"}, mode = SaMode.OR)
    public R<OvertimeDetailVO> detail(@PathVariable Long id) {
        return R.ok(service.detail(id));
    }

    @GetMapping("/overtime-requests/options")
    @SaCheckPermission("hr:overtime:apply")
    public R<OvertimeOptionsVO> options() {
        return R.ok(service.options());
    }

    @PostMapping("/overtime-requests/preview")
    @RepeatSubmit.Disabled
    @SysLog(value = "预览加班申请", logParams = false)
    @SaCheckPermission("hr:overtime:apply")
    public R<OvertimePreviewVO> preview(@RequestBody @Valid OvertimeDraftDTO input) {
        return R.ok(service.preview(input));
    }

    @PostMapping("/overtime-requests")
    @RepeatSubmit.Disabled
    @SysLog(value = "创建独立加班申请", logParams = false)
    @SaCheckPermission("hr:overtime:apply")
    public R<OvertimeDetailVO> create(@RequestHeader("Idempotency-Key") String key,
                                      @RequestBody @Valid OvertimeDraftDTO input) {
        return R.ok(service.create(input, key));
    }

    @PutMapping("/overtime-requests/{id}")
    @RepeatSubmit
    @SysLog(value = "修改加班草稿", logParams = false)
    @SaCheckPermission("hr:overtime:apply")
    public R<OvertimeDetailVO> update(@PathVariable Long id, @RequestBody @Valid OvertimeDraftDTO input) {
        return R.ok(service.update(id, input));
    }

    @DeleteMapping("/overtime-requests/{id}")
    @RepeatSubmit
    @SysLog(value = "删除加班草稿", logParams = false)
    @SaCheckPermission("hr:overtime:apply")
    public R<Void> delete(@PathVariable Long id, @RequestParam Integer version) {
        service.delete(id, version);
        return R.ok();
    }

    @PostMapping("/overtime-requests/{id}/submit")
    @RepeatSubmit
    @SysLog(value = "提交加班核定", logParams = false)
    @SaCheckPermission("hr:overtime:apply")
    public R<OvertimeDetailVO> submit(@PathVariable Long id, @RequestBody @Valid VersionDTO input) {
        return R.ok(service.submit(id, input));
    }

    @PostMapping("/overtime-requests/{id}/cancel")
    @RepeatSubmit
    @SysLog(value = "撤回加班申请", logParams = false)
    @SaCheckPermission("hr:overtime:cancel")
    public R<OvertimeDetailVO> cancel(@PathVariable Long id, @RequestBody @Valid ReasonVersionDTO input) {
        return R.ok(service.cancel(id, input));
    }

    @PostMapping("/overtime-requests/{id}/review-hours")
    @RepeatSubmit
    @SysLog(value = "核定加班分钟", logParams = false)
    @SaCheckPermission("hr:overtime:verify")
    public R<OvertimeDetailVO> reviewHours(@PathVariable Long id,
                                           @RequestBody @Valid OvertimeHoursReviewDTO input) {
        return R.ok(service.reviewHours(id, input));
    }

    @PostMapping("/overtime-requests/{id}/review-pay")
    @RepeatSubmit
    @SysLog(value = "核价加班费", logParams = false)
    @SaCheckPermission("hr:overtime:price")
    public R<OvertimeDetailVO> reviewPay(@PathVariable Long id,
                                         @RequestBody @Valid OvertimePayReviewDTO input) {
        return R.ok(service.reviewPay(id, input));
    }

    @PostMapping("/overtime-requests/{id}/review-reject")
    @RepeatSubmit
    @SysLog(value = "拒绝加班核定", logParams = false)
    @SaCheckPermission("hr:overtime:verify")
    public R<OvertimeDetailVO> reviewReject(@PathVariable Long id,
                                            @RequestBody @Valid ReasonVersionDTO input) {
        return R.ok(service.reviewReject(id, input));
    }

    @GetMapping("/overtime-requests/{id}/settlement")
    @SysLog(value = "读取加班结算依据", logParams = false)
    @SaCheckPermission(value = {"hr:overtime:mine", "hr:overtime:finance", "hr:overtime:verify"}, mode = SaMode.OR)
    public R<OvertimeSettlementVO> settlement(@PathVariable Long id) {
        return R.ok(settlement.detail(id));
    }

    @PostMapping("/overtime-requests/{id}/settlement/retry")
    @RepeatSubmit
    @SysLog(value = "重试加班结算", logParams = false)
    @SaCheckPermission("hr:overtime:retry")
    public R<OvertimeSettlementVO> retry(@PathVariable Long id, @RequestBody @Valid ReasonVersionDTO input) {
        return R.ok(settlement.retry(id, input));
    }

    @PostMapping("/overtime-requests/{id}/settlement/resolve")
    @RepeatSubmit
    @SysLog(value = "处置加班结算异常", logParams = false)
    @SaCheckPermission("hr:overtime:resolve")
    public R<OvertimeSettlementVO> resolve(@PathVariable Long id,
                                           @RequestBody @Valid OvertimeResolutionDTO input) {
        return R.ok(settlement.resolve(id, input));
    }

    @GetMapping("/overtime-requests/export")
    @SysLog(value = "导出加班台账", logParams = false)
    @SaCheckPermission("hr:overtime:export")
    public void export(@Valid @ModelAttribute OvertimeQuery query, HttpServletResponse response) {
        ExcelUtil.exportExcel(service.export(query, false), "加班申请", OvertimeExportVO.class, response);
    }

    @GetMapping("/overtime-requests/mine/export")
    @SysLog(value = "导出本人加班记录", logParams = false)
    @SaCheckPermission("hr:overtime:mine")
    public void exportMine(@Valid @ModelAttribute OvertimeQuery query, HttpServletResponse response) {
        ExcelUtil.exportExcel(service.export(query, true), "本人加班", OvertimeExportVO.class, response);
    }

    @GetMapping("/overtime-types")
    @SaCheckPermission("hr:overtime-type:list")
    public R<List<OvertimeTypeVO>> listTypes() {
        return R.ok(typeService.list());
    }

    @GetMapping("/overtime-types/{id}")
    @SaCheckPermission("hr:overtime-type:list")
    public R<OvertimeTypeVO> detailType(@PathVariable Long id) {
        return R.ok(typeService.detail(id));
    }

    @PostMapping("/overtime-types")
    @RepeatSubmit
    @SysLog(value = "新增停用加班类型", logParams = false)
    @SaCheckPermission("hr:overtime-type:add")
    public R<OvertimeTypeVO> createType(@RequestBody @Valid OvertimeTypeDTO input) {
        return R.ok(typeService.save(null, input));
    }

    @PutMapping("/overtime-types/{id}")
    @RepeatSubmit
    @SysLog(value = "修改加班类型", logParams = false)
    @SaCheckPermission("hr:overtime-type:edit")
    public R<OvertimeTypeVO> updateType(@PathVariable Long id, @RequestBody @Valid OvertimeTypeDTO input) {
        return R.ok(typeService.save(id, input));
    }

    @PostMapping("/overtime-types/{id}/status")
    @RepeatSubmit
    @SysLog(value = "启停加班类型", logParams = false)
    @SaCheckPermission("hr:overtime-type:edit")
    public R<OvertimeTypeVO> statusType(@PathVariable Long id, @RequestBody @Valid OvertimeTypeStatusDTO input) {
        return R.ok(typeService.changeStatus(id, input));
    }
}
