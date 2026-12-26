package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaTimesheet;
import com.cloudflow.oa.domain.dto.ActivityCostRequest;
import com.cloudflow.oa.domain.dto.ActivityTypeRequest;
import com.cloudflow.oa.domain.dto.TimesheetSaveRequest;
import com.cloudflow.oa.domain.vo.ActivityCostVO;
import com.cloudflow.oa.domain.vo.ActivityTypeVO;
import com.cloudflow.oa.domain.vo.OaIdentityReference;
import com.cloudflow.oa.domain.vo.ProjectTaskVO;
import com.cloudflow.oa.domain.vo.ProjectVO;
import com.cloudflow.oa.domain.vo.TimesheetDetailVO;
import com.cloudflow.oa.domain.vo.TimesheetVO;
import com.cloudflow.oa.mapper.OaIdentityReferenceMapper;
import com.cloudflow.oa.service.impl.OaActivityCatalogService;
import com.cloudflow.oa.service.impl.OaProjectAccountingService;
import com.cloudflow.oa.service.impl.OaRecordSupport;
import com.cloudflow.oa.service.impl.OaBusinessRuleService;
import com.cloudflow.oa.service.impl.OaTimesheetService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 工时单与活动费率目录统一控制器。
 */
@RestController
@RequiredArgsConstructor
public class TimesheetController {

    private final OaTimesheetService service;
    private final OaProjectAccountingService accounting;
    private final OaActivityCatalogService activityCatalogService;
    private final OaIdentityReferenceMapper identities;

    @GetMapping({"/timesheets", "/timesheets/list"})
    @SaCheckPermission("oa:timesheet:list")
    public R<PageResult<TimesheetVO>> list(@RequestParam(required = false) String status,
                                           @RequestParam(defaultValue = "false") boolean review,
                                           PageQuery page) {
        boolean canViewCost = canViewCost();
        PageResult<OaTimesheet> result = service.page(status, review, page);
        List<TimesheetVO> items = result.getItems() == null
                ? List.of()
                : result.getItems().stream().map(item -> TimesheetVO.from(item, canViewCost)).toList();
        return R.ok(new PageResult<>(items, result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    @GetMapping("/timesheets/employee")
    @SaCheckPermission("oa:timesheet:list")
    public R<OaIdentityReference> employee() {
        return R.ok(service.employee());
    }

    @GetMapping("/timesheets/projects")
    @SaCheckPermission("oa:timesheet:list")
    public R<List<ProjectVO>> projects(@RequestParam(required = false) LocalDate from,
                                       @RequestParam(required = false) LocalDate to) {
        boolean canViewCost = canViewCost();
        return R.ok(service.availableProjects(from, to).stream()
                .map(project -> ProjectVO.from(project, canViewCost))
                .toList());
    }

    @GetMapping("/timesheets/projects/{id}/tasks")
    @SaCheckPermission("oa:timesheet:list")
    public R<List<ProjectTaskVO>> tasks(@PathVariable("id") Long id,
                                        @RequestParam(required = false) LocalDate from,
                                        @RequestParam(required = false) LocalDate to) {
        return R.ok(service.availableTasks(id, from, to).stream().map(ProjectTaskVO::from).toList());
    }

    @GetMapping("/timesheets/{id}")
    @SaCheckPermission("oa:timesheet:list")
    public R<TimesheetDetailVO> detail(@PathVariable("id") Long id) {
        return R.ok(TimesheetDetailVO.from(service.detail(id), canViewCost()));
    }

    @PostMapping("/timesheets")
    @SaCheckPermission("oa:timesheet:edit")
    @RepeatSubmit
    @SysLog("保存本人工时")
    public R<Long> save(@RequestBody TimesheetSaveRequest request) {
        return OaBusinessRuleService.attachWarnings(R.ok(service.save(request == null ? null : request.toDto())));
    }

    @PostMapping("/timesheets/{id}/submit")
    @SaCheckPermission("oa:timesheet:submit")
    @RepeatSubmit
    @SysLog("提交工时审批")
    public R<Void> submit(@PathVariable("id") Long id) {
        service.submit(id);
        return OaBusinessRuleService.attachWarnings(R.ok());
    }

    @DeleteMapping("/timesheets/{id}")
    @SaCheckPermission("oa:timesheet:remove")
    @SysLog("删除草稿工时")
    public R<Void> remove(@PathVariable("id") Long id) {
        service.remove(id);
        return R.ok();
    }

    @PostMapping("/timesheets/projects/{id}/recalculate")
    @SaCheckPermission("oa:project-cost:recalculate")
    @RepeatSubmit
    @SysLog("重算项目成本")
    public R<Void> recalculate(@PathVariable("id") Long id) {
        accounting.recalculateRequested(id);
        return R.ok();
    }

    @PostMapping("/timesheets/projects/recalculate")
    @SaCheckPermission("oa:project-cost:recalculate")
    @RepeatSubmit
    @SysLog("全量重算项目工时与成本")
    public R<Integer> recalculateAll() {
        return R.ok(accounting.recalculateAll());
    }

    // ==================== 活动类型与费率目录 ====================

    @GetMapping({"/activity-catalog/types", "/activity-catalog/list"})
    @SaCheckPermission(value = {"oa:timesheet:list", "oa:activity-cost:list"}, mode = SaMode.OR)
    public R<List<ActivityTypeVO>> types() {
        return R.ok(activityCatalogService.types().stream().map(ActivityTypeVO::from).toList());
    }

    @PostMapping({"/activity-catalog/types", "/activity-catalog"})
    @SaCheckPermission("oa:activity-type:edit")
    @RepeatSubmit
    @SysLog("保存工时活动类型")
    public R<Long> saveType(@RequestBody ActivityTypeRequest type) {
        return R.ok(activityCatalogService.saveType(type == null ? null : type.toEntity()));
    }

    @GetMapping("/activity-catalog/costs")
    @SaCheckPermission("oa:activity-cost:list")
    public R<List<ActivityCostVO>> costs(@RequestParam(required = false) Long typeId) {
        boolean canViewCost = canViewCost();
        return R.ok(activityCatalogService.costs(typeId).stream()
                .map(cost -> ActivityCostVO.from(cost, canViewCost))
                .toList());
    }

    @PostMapping("/activity-catalog/costs")
    @SaCheckPermission("oa:activity-cost:edit")
    @RepeatSubmit
    @SysLog("保存工时单价")
    public R<Long> saveCost(@RequestBody ActivityCostRequest cost) {
        return R.ok(activityCatalogService.saveCost(cost == null ? null : cost.toEntity()));
    }

    @GetMapping("/activity-catalog/employees")
    @SaCheckPermission("oa:activity-cost:list")
    public R<List<OaIdentityReference>> employees() {
        return R.ok(identities.employees(OaRecordSupport.tenantId()));
    }

    @GetMapping("/activity-catalog/job-levels")
    @SaCheckPermission("oa:activity-cost:list")
    public R<List<OaIdentityReference>> jobLevels() {
        return R.ok(identities.jobLevels(OaRecordSupport.tenantId()));
    }

    private static boolean canViewCost() {
        return StpUtil.hasPermission("oa:activity-cost:list");
    }
}
