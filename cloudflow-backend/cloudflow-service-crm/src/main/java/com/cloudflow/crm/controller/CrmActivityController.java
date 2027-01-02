package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.dto.CrmActivityQuery;
import com.cloudflow.crm.domain.dto.CrmActivityRequest;
import com.cloudflow.crm.domain.vo.CrmActivityDetailVO;
import com.cloudflow.crm.domain.vo.CrmActivityVO;
import com.cloudflow.crm.domain.vo.CrmTimelineItemVO;
import com.cloudflow.crm.service.impl.CrmActivityService;
import com.cloudflow.crm.service.impl.CrmReferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/activity")
@RequiredArgsConstructor
public class CrmActivityController {
    private final CrmActivityService service;
    private final com.cloudflow.crm.service.impl.CrmFieldCheckinService fieldCheckinService;

    @GetMapping({"/list", "/calendar"})
    @SaCheckPermission("crm:activity:list")
    public R<PageResult<CrmActivityVO>> list(CrmActivityQuery query, PageQuery page) {
        PageResult<CrmActivity> result = service.page(query, page);
        List<CrmActivityVO> rows = result.getItems().stream().map(CrmActivityVO::from).toList();
        return R.ok(new PageResult<>(rows, result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    @GetMapping("/contracts")
    @SaCheckPermission("crm:activity:list")
    public R<PageResult<CrmReferenceService.ContractChoice>> contractChoices(@RequestParam Long customerId, PageQuery page) {
        return R.ok(service.contractChoices(customerId, page));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("crm:activity:list")
    public R<CrmActivityDetailVO> detail(@PathVariable Long id) {
        return R.ok(service.detail(id));
    }

    @PostMapping
    @RepeatSubmit
    @SysLog("新增CRM活动")
    @SaCheckPermission("crm:activity:add")
    public R<CrmActivityDetailVO> create(@Valid @RequestBody CrmActivityRequest request) {
        request.getActivity().setActivityId(null);
        return R.ok(service.save(request));
    }

    @PutMapping
    @RepeatSubmit
    @SysLog("修改CRM活动")
    @SaCheckPermission("crm:activity:edit")
    public R<CrmActivityDetailVO> update(@Valid @RequestBody CrmActivityRequest request) {
        if (request.getActivity().getActivityId() == null) {
            return R.fail("活动ID不能为空");
        }
        return R.ok(service.save(request));
    }

    @PostMapping("/{id}/complete")
    @RepeatSubmit
    @SysLog("完成CRM活动")
    @SaCheckPermission("crm:activity:edit")
    public R<CrmActivityDetailVO> complete(@PathVariable Long id, @RequestBody Completion request) {
        return R.ok(service.changeStatus(id, "COMPLETED", request.version(), request.resultSummary(), request.nextAction(), request.generateFollowUp()));
    }

    @PostMapping("/{id}/cancel")
    @RepeatSubmit
    @SysLog("取消CRM活动")
    @SaCheckPermission("crm:activity:edit")
    public R<CrmActivityDetailVO> cancel(@PathVariable Long id, @RequestBody Completion request) {
        return R.ok(service.changeStatus(id, "CANCELLED", request.version(), null, null, false));
    }

    @PostMapping("/{id}/next")
    @RepeatSubmit
    @SysLog("创建后续CRM活动")
    @SaCheckPermission("crm:activity:add")
    public R<CrmActivityDetailVO> createNext(@PathVariable Long id, @Valid @RequestBody CrmActivityRequest request) {
        return R.ok(service.next(id, request));
    }

    @PostMapping("/{id}/respond")
    @RepeatSubmit
    @SysLog("回复CRM活动邀请")
    @SaCheckPermission("crm:activity:list")
    public R<Void> respond(@PathVariable Long id, @RequestBody Response request) {
        service.respond(id, request.acceptanceStatus());
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @SysLog("删除CRM活动")
    @SaCheckPermission("crm:activity:remove")
    public R<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return R.ok();
    }

    @GetMapping("/field-checkins")
    @SaCheckPermission("crm:activity:list")
    public R<List<com.cloudflow.crm.service.impl.CrmFieldCheckinService.FieldCheckinVO>> listFieldCheckins(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long userId) {
        return R.ok(fieldCheckinService.listCheckins(customerId, userId));
    }

    @PostMapping("/field-checkins")
    @RepeatSubmit
    @SysLog("提交CRM结构化外勤签到")
    @SaCheckPermission("crm:activity:add")
    public R<com.cloudflow.crm.service.impl.CrmFieldCheckinService.FieldCheckinVO> createFieldCheckin(
            @RequestBody com.cloudflow.crm.service.impl.CrmFieldCheckinService.FieldCheckinCreateRequest request) {
        return R.ok(fieldCheckinService.createCheckin(request));
    }

    @GetMapping("/customer/{customerId}/timeline")
    @SaCheckPermission("crm:customer:list")
    public R<PageResult<CrmTimelineItemVO>> timeline(@PathVariable Long customerId,
            @RequestParam(required = false) String type, PageQuery page) {
        return R.ok(service.timeline(customerId, type, page));
    }

    public record Completion(Integer version, String resultSummary, String nextAction, boolean generateFollowUp) { }
    public record Response(String acceptanceStatus) { }
}
