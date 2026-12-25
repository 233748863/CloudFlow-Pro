package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.Hr360EvaluatorInvitePayload;
import com.cloudflow.hr.domain.dto.Hr360EvaluatorResponsePayload;
import com.cloudflow.hr.domain.dto.HrPerfDistributionCheckPayload;
import com.cloudflow.hr.domain.dto.HrPerfDistributionRulePayload;
import com.cloudflow.hr.domain.dto.HrPerformanceInterviewPayload;
import com.cloudflow.hr.domain.dto.HrPerformanceObjectiveTreePayload;
import com.cloudflow.hr.domain.dto.HrPerformanceResultUpdatePayload;
import com.cloudflow.hr.domain.dto.HrPerformanceSalaryAdjustmentRequest;
import com.cloudflow.hr.domain.dto.HrPerformanceSplitPayload;
import com.cloudflow.hr.domain.dto.performance.HrPerformanceCommonQueryDTO;
import com.cloudflow.hr.domain.vo.performance.Hr360AggregateVO;
import com.cloudflow.hr.domain.vo.performance.Hr360EvaluatorRowVO;
import com.cloudflow.hr.domain.vo.performance.HrPerfDistributionRuleVO;
import com.cloudflow.hr.domain.vo.performance.HrPerfDistributionValidateVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceInterviewVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceObjectiveTreeVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceObjectiveVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceOverviewVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceSalaryAdjustmentVO;
import com.cloudflow.hr.service.IHrPerformance360Service;
import com.cloudflow.hr.service.IHrPerformanceDistributionService;
import com.cloudflow.hr.service.IHrPerformanceService;
import lombok.RequiredArgsConstructor;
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

import java.util.List;

/**
 * HR 绩效目标树、360 评估、强制分布、绩效调薪与绩效面谈统一控制器（彻底废弃 V1 原始 CRUD 绕过入口）。
 */
@RestController
@RequestMapping("/performance")
@RequiredArgsConstructor
public class HrPerformanceController {

    private final IHrPerformanceService hrPerformanceService;
    private final IHrPerformance360Service hrPerformance360Service;
    private final IHrPerformanceDistributionService hrPerformanceDistributionService;

    // ==================== 绩效目标树与工作流 ====================

    @SysLog("新增HR绩效目标树")
    @RepeatSubmit
    @PostMapping("/objective")
    @SaCheckPermission("hr:performance:add")
    public R<Long> createPerformanceObjective(@RequestBody HrPerformanceObjectiveTreePayload payload) {
        return R.ok(hrPerformanceService.createObjective(payload));
    }

    @GetMapping("/objective/list")
    @SaCheckPermission("hr:performance:list")
    public R<PageResult<HrPerformanceObjectiveVO>> listPerformanceObjectives(@Validated @ModelAttribute HrPerformanceCommonQueryDTO query) {
        return R.ok(hrPerformanceService.listObjectives(query));
    }

    @GetMapping("/objective/{id}")
    @SaCheckPermission("hr:performance:view")
    public R<HrPerformanceObjectiveTreeVO> getPerformanceObjective(@PathVariable Long id) {
        return R.ok(hrPerformanceService.getObjectiveTree(id));
    }

    @GetMapping("/objective/{id}/tree")
    @SaCheckPermission("hr:performance:view")
    public R<HrPerformanceObjectiveTreeVO> getPerformanceObjectiveTree(@PathVariable Long id) {
        return R.ok(hrPerformanceService.getObjectiveTree(id));
    }

    @GetMapping("/overview")
    @SaCheckPermission("hr:performance:view")
    public R<HrPerformanceOverviewVO> getPerformanceOverview() {
        return R.ok(hrPerformanceService.getOverview());
    }

    @SysLog("保存HR绩效分解子任务")
    @RepeatSubmit
    @PostMapping("/assignment/{parentId}/children")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> savePerformanceAssignmentChildren(@PathVariable Long parentId,
                                                     @RequestBody HrPerformanceSplitPayload payload) {
        hrPerformanceService.saveAssignmentChildren(parentId, payload);
        return R.ok();
    }

    @SysLog("更新HR绩效实绩")
    @RepeatSubmit
    @PostMapping("/result")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> updatePerformanceResult(@RequestBody HrPerformanceResultUpdatePayload payload) {
        hrPerformanceService.updateResult(payload);
        return R.ok();
    }

    @SysLog("提交HR绩效计划")
    @RepeatSubmit
    @PostMapping("/objective/{id}/submit-plan")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> submitPerformancePlan(@PathVariable Long id) {
        hrPerformanceService.submitPlan(id);
        return R.ok();
    }

    @SysLog("提交HR绩效结果")
    @RepeatSubmit
    @PostMapping("/objective/{id}/submit-result")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> submitPerformanceResult(@PathVariable Long id) {
        hrPerformanceService.submitResult(id);
        return R.ok();
    }

    // ==================== 绩效调薪联动 ====================

    @GetMapping("/salary-adjustments")
    @SaCheckPermission("hr:performance:list")
    public R<List<HrPerformanceSalaryAdjustmentVO>> listSalaryAdjustments(@Validated @ModelAttribute HrPerformanceCommonQueryDTO query) {
        return R.ok(hrPerformanceService.listSalaryAdjustments(query));
    }

    @SysLog("创建HR绩效调薪申请")
    @RepeatSubmit
    @PostMapping("/objective/{id}/salary-adjustment")
    @SaCheckPermission("hr:performance:edit")
    public R<Long> createSalaryAdjustment(@PathVariable Long id,
                                          @RequestBody HrPerformanceSalaryAdjustmentRequest payload) {
        return R.ok(hrPerformanceService.createSalaryAdjustment(id, payload));
    }

    // ==================== 360 评估 ====================

    @SysLog("发起HR绩效360评估邀请")
    @RepeatSubmit
    @PostMapping("/360/invite")
    @SaCheckPermission("hr:performance:edit")
    public R<List<Long>> invite360(@RequestBody Hr360EvaluatorInvitePayload payload) {
        return R.ok(hrPerformance360Service.inviteEvaluators(payload));
    }

    @SysLog("提交HR绩效360评估打分")
    @RepeatSubmit
    @PostMapping("/360/response")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> submit360Response(@RequestBody Hr360EvaluatorResponsePayload payload) {
        hrPerformance360Service.submitResponse(payload);
        return R.ok();
    }

    @SysLog("取消HR绩效360评估邀请")
    @RepeatSubmit
    @PostMapping("/360/evaluator/{id}/cancel")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> cancel360Evaluator(@PathVariable Long id) {
        hrPerformance360Service.cancelEvaluator(id);
        return R.ok();
    }

    @GetMapping("/360/evaluators")
    @SaCheckPermission("hr:performance:view")
    public R<List<Hr360EvaluatorRowVO>> list360Evaluators(@RequestParam Long objectiveId,
                                                          @RequestParam(required = false) Long evaluateeId) {
        return R.ok(hrPerformance360Service.listEvaluators(objectiveId, evaluateeId));
    }

    @GetMapping("/360/pending")
    @SaCheckPermission("hr:performance:view")
    public R<List<Hr360EvaluatorRowVO>> list360Pending(@RequestParam Long evaluatorId) {
        return R.ok(hrPerformance360Service.listPendingForEvaluator(evaluatorId));
    }

    @SysLog("聚合HR绩效360评估结果")
    @RepeatSubmit
    @PostMapping("/360/aggregate")
    @SaCheckPermission("hr:performance:edit")
    public R<Hr360AggregateVO> aggregate360(@RequestParam Long objectiveId, @RequestParam Long evaluateeId) {
        return R.ok(hrPerformance360Service.aggregate(objectiveId, evaluateeId));
    }

    // ==================== 强制分布规则 ====================

    @GetMapping("/distribution/rules")
    @SaCheckPermission("hr:performance:view")
    public R<List<HrPerfDistributionRuleVO>> listDistributionRules(@RequestParam(required = false) Long objectiveId) {
        return R.ok(hrPerformanceDistributionService.listRules(objectiveId));
    }

    @SysLog("保存HR绩效强制分布规则")
    @RepeatSubmit
    @PostMapping("/distribution/rules")
    @SaCheckPermission("hr:performance:edit")
    public R<Long> saveDistributionRule(@RequestBody HrPerfDistributionRulePayload payload) {
        return R.ok(hrPerformanceDistributionService.saveRule(payload));
    }

    @SysLog("删除HR绩效强制分布规则")
    @DeleteMapping("/distribution/rules/{id}")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> deleteDistributionRule(@PathVariable Long id) {
        hrPerformanceDistributionService.deleteRule(id);
        return R.ok();
    }

    @RepeatSubmit
    @PostMapping("/distribution/validate")
    @SaCheckPermission("hr:performance:view")
    public R<HrPerfDistributionValidateVO> validateDistribution(@RequestBody HrPerfDistributionCheckPayload payload) {
        return R.ok(hrPerformanceDistributionService.validate(payload));
    }

    // ==================== 绩效面谈记录 ====================

    @GetMapping("/interviews")
    @SaCheckPermission("hr:performance:view")
    public R<List<HrPerformanceInterviewVO>> listInterviews(@Validated @ModelAttribute HrPerformanceCommonQueryDTO query) {
        return R.ok(hrPerformanceService.listInterviews(query));
    }

    @SysLog("新增HR绩效面谈记录")
    @RepeatSubmit
    @PostMapping("/interviews")
    @SaCheckPermission("hr:performance:edit")
    public R<Long> createInterview(@RequestBody HrPerformanceInterviewPayload payload) {
        return R.ok(hrPerformanceService.createInterview(payload));
    }

    @SysLog("修改HR绩效面谈记录")
    @PutMapping("/interviews/{id}")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> updateInterview(@PathVariable Long id, @RequestBody HrPerformanceInterviewPayload payload) {
        hrPerformanceService.updateInterview(id, payload);
        return R.ok();
    }

    @SysLog("删除HR绩效面谈记录")
    @DeleteMapping("/interviews/{id}")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> deleteInterview(@PathVariable Long id) {
        hrPerformanceService.deleteInterview(id);
        return R.ok();
    }

    @SysLog("确认HR绩效面谈记录")
    @RepeatSubmit
    @PostMapping("/interviews/{id}/confirm")
    @SaCheckPermission("hr:performance:edit")
    public R<Void> confirmInterview(@PathVariable Long id) {
        hrPerformanceService.confirmInterview(id);
        return R.ok();
    }
}
