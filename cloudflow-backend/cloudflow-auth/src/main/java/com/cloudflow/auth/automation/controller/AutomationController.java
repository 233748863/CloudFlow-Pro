package com.cloudflow.auth.automation.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.automation.dto.AutoRuleSaveDTO;
import com.cloudflow.auth.automation.dto.AutoRuleStatusDTO;
import com.cloudflow.auth.automation.dto.AutoRuleTestRunDTO;
import com.cloudflow.auth.automation.service.AutomationRuleService;
import com.cloudflow.auth.automation.vo.AutoRuleCreateVO;
import com.cloudflow.auth.automation.vo.AutoRuleVO;
import com.cloudflow.auth.automation.vo.AutoRunDetailVO;
import com.cloudflow.auth.automation.vo.AutoRunVO;
import com.cloudflow.auth.automation.vo.DomainEventCatalogVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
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

/**
 * 跨模块无代码事件自动化引擎管理控制器（V2-SYS-01）。
 */
@RestController
@RequestMapping("/system/automation")
@RequiredArgsConstructor
public class AutomationController {

    private final AutomationRuleService automationRuleService;

    @GetMapping("/events/catalog")
    @SaCheckPermission("system:automation:list")
    public R<List<DomainEventCatalogVO>> listEventCatalog(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) Boolean automationOnly,
            @RequestParam(required = false) Boolean webhookOnly) {
        return R.ok(automationRuleService.listEventCatalog(module, automationOnly, webhookOnly));
    }

    @GetMapping("/rules")
    @SaCheckPermission("system:automation:list")
    public R<List<AutoRuleVO>> listRules(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String triggerType,
            @RequestParam(required = false) String status) {
        return R.ok(automationRuleService.listRules(keyword, triggerType, status));
    }

    @GetMapping("/rules/{ruleId}")
    @SaCheckPermission("system:automation:list")
    public R<AutoRuleVO> getRule(@PathVariable Long ruleId) {
        return R.ok(automationRuleService.getRule(ruleId));
    }

    @PostMapping("/rules")
    @SaCheckPermission("system:automation:manage")
    @RepeatSubmit
    @SysLog("新增无代码自动化规则")
    public R<AutoRuleCreateVO> createRule(@Valid @RequestBody AutoRuleSaveDTO dto) {
        return R.ok(automationRuleService.createRule(dto));
    }

    @PutMapping("/rules/{ruleId}")
    @SaCheckPermission("system:automation:manage")
    @RepeatSubmit
    @SysLog("修改无代码自动化规则")
    public R<AutoRuleVO> updateRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody AutoRuleSaveDTO dto) {
        return R.ok(automationRuleService.updateRule(ruleId, dto));
    }

    @PutMapping("/rules/{ruleId}/status")
    @SaCheckPermission("system:automation:manage")
    @RepeatSubmit
    @SysLog("切换无代码自动化规则状态")
    public R<AutoRuleVO> updateRuleStatus(
            @PathVariable Long ruleId,
            @Valid @RequestBody AutoRuleStatusDTO dto) {
        return R.ok(automationRuleService.updateRuleStatus(ruleId, dto));
    }

    @DeleteMapping("/rules/{ruleId}")
    @SaCheckPermission("system:automation:manage")
    @SysLog("删除无代码自动化规则")
    public R<Void> deleteRule(@PathVariable Long ruleId) {
        automationRuleService.deleteRule(ruleId);
        return R.ok();
    }

    @PostMapping("/rules/{ruleId}/test-run")
    @SaCheckPermission("system:automation:manage")
    @RepeatSubmit.Disabled
    @SysLog("试跑测试无代码自动化规则")
    public R<AutoRunDetailVO> testRunRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody(required = false) AutoRuleTestRunDTO dto) {
        return R.ok(automationRuleService.testRunRule(ruleId, dto));
    }

    @GetMapping("/rules/{ruleId}/runs")
    @SaCheckPermission("system:automation:run-view")
    public R<PageResult<AutoRunVO>> listRuleRuns(
            @PathVariable Long ruleId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String traceId,
            PageQuery pageQuery) {
        return R.ok(automationRuleService.listRuns(ruleId, status, traceId, pageQuery));
    }

    @GetMapping("/runs")
    @SaCheckPermission("system:automation:run-view")
    public R<PageResult<AutoRunVO>> listRuns(
            @RequestParam(required = false) Long ruleId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String traceId,
            PageQuery pageQuery) {
        return R.ok(automationRuleService.listRuns(ruleId, status, traceId, pageQuery));
    }

    @GetMapping("/runs/{runId}")
    @SaCheckPermission("system:automation:run-view")
    public R<AutoRunDetailVO> getRunDetail(@PathVariable Long runId) {
        return R.ok(automationRuleService.getRunDetail(runId));
    }

    @PostMapping("/runs/{runId}/replay")
    @SaCheckPermission("system:automation:replay")
    @RepeatSubmit
    @SysLog("失败步骤断点重跑自动化规则")
    public R<AutoRunDetailVO> replayFailedRun(@PathVariable Long runId) {
        return R.ok(automationRuleService.replayFailedRun(runId));
    }
}
