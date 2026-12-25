package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaBudgetAdjustment;
import com.cloudflow.oa.domain.OaBudgetLedger;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.OaBudgetSubject;
import com.cloudflow.oa.domain.dto.BudgetAdjustmentRequest;
import com.cloudflow.oa.domain.dto.BudgetLedgerQuery;
import com.cloudflow.oa.domain.dto.BudgetPlanRequest;
import com.cloudflow.oa.domain.dto.BudgetSubjectRequest;
import com.cloudflow.oa.domain.vo.BudgetAdjustmentVO;
import com.cloudflow.oa.domain.vo.BudgetExecutionSummaryVO;
import com.cloudflow.oa.domain.vo.BudgetLedgerVO;
import com.cloudflow.oa.domain.vo.BudgetPlanVO;
import com.cloudflow.oa.domain.vo.BudgetSubjectVO;
import com.cloudflow.oa.service.IOaBudgetService;
import lombok.RequiredArgsConstructor;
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
 * 预算管控中心控制器（完整保留 CRM Feign 路由 POST /budget/plan 与 GET /budget/plan/list）。
 */
@RestController
@RequestMapping("/budget")
@RequiredArgsConstructor
public class BudgetController {

    private final IOaBudgetService oaBudgetService;

    @GetMapping("/plan/list")
    @SaCheckPermission("oa:budget:list")
    public R<PageResult<BudgetPlanVO>> planList(BudgetPlanRequest query, PageQuery pageQuery) {
        PageResult<OaBudgetPlan> page = oaBudgetService.queryBudgetPage(query == null ? new OaBudgetPlan() : query.toEntity(), pageQuery);
        List<BudgetPlanVO> items = page.getItems() == null
                ? List.of()
                : page.getItems().stream().map(BudgetPlanVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/plan/{id}")
    @SaCheckPermission("oa:budget:list")
    public R<BudgetPlanVO> planDetail(@PathVariable("id") Long id) {
        try {
            return R.ok(BudgetPlanVO.from(oaBudgetService.getBudgetDetail(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/subject/list")
    @SaCheckPermission("oa:budget:list")
    public R<PageResult<BudgetSubjectVO>> subjectList(BudgetSubjectRequest query, PageQuery pageQuery) {
        PageResult<OaBudgetSubject> page = oaBudgetService.querySubjectPage(query == null ? new OaBudgetSubject() : query.toEntity(), pageQuery);
        List<BudgetSubjectVO> items = page.getItems() == null
                ? List.of()
                : page.getItems().stream().map(BudgetSubjectVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/adjustment/list")
    @SaCheckPermission("oa:budget:list")
    public R<PageResult<BudgetAdjustmentVO>> adjustmentList(BudgetAdjustmentRequest query, PageQuery pageQuery) {
        PageResult<OaBudgetAdjustment> page = oaBudgetService.queryAdjustmentPage(query == null ? new OaBudgetAdjustment() : query.toEntity(), pageQuery);
        List<BudgetAdjustmentVO> items = page.getItems() == null
                ? List.of()
                : page.getItems().stream().map(BudgetAdjustmentVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @SysLog("新增预算")
    @RepeatSubmit
    @PostMapping("/plan")
    @SaCheckPermission("oa:budget:add")
    public R<Void> addPlan(@RequestBody BudgetPlanRequest plan) {
        try {
            return R.result(oaBudgetService.createBudget(plan == null ? null : plan.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改预算")
    @PutMapping("/plan")
    @SaCheckPermission("oa:budget:edit")
    public R<Void> editPlan(@RequestBody BudgetPlanRequest plan) {
        try {
            return R.result(oaBudgetService.updateBudget(plan == null ? null : plan.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交预算")
    @RepeatSubmit
    @PostMapping("/plan/submit/{id}")
    @SaCheckPermission("oa:budget:submit")
    public R<Void> submitPlan(@PathVariable("id") Long id) {
        try {
            return R.result(oaBudgetService.submitBudget(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增预算科目")
    @RepeatSubmit
    @PostMapping("/subject")
    @SaCheckPermission("oa:budget:subject")
    public R<Void> addSubject(@RequestBody BudgetSubjectRequest subject) {
        try {
            return R.result(oaBudgetService.createSubject(subject == null ? null : subject.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改预算科目")
    @PutMapping("/subject")
    @SaCheckPermission("oa:budget:subject")
    public R<Void> editSubject(@RequestBody BudgetSubjectRequest subject) {
        try {
            return R.result(oaBudgetService.updateSubject(subject == null ? null : subject.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增预算调整")
    @RepeatSubmit
    @PostMapping("/adjustment")
    @SaCheckPermission("oa:budget:adjustment")
    public R<Void> addAdjustment(@RequestBody BudgetAdjustmentRequest adjustment) {
        try {
            return R.result(oaBudgetService.createAdjustment(adjustment == null ? null : adjustment.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交预算调整")
    @RepeatSubmit
    @PostMapping("/adjustment/submit/{id}")
    @SaCheckPermission("oa:budget:adjustment")
    public R<Void> submitAdjustment(@PathVariable("id") Long id) {
        try {
            return R.result(oaBudgetService.submitAdjustment(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping({"/execution/ledger", "/ledger/list"})
    @SaCheckPermission("oa:budget:list")
    public R<PageResult<BudgetLedgerVO>> ledger(BudgetLedgerQuery query, PageQuery pageQuery) {
        PageResult<OaBudgetLedger> page = oaBudgetService.queryLedgerPage(query == null ? new OaBudgetLedger() : query.toEntity(), pageQuery);
        List<BudgetLedgerVO> items = page.getItems() == null
                ? List.of()
                : page.getItems().stream().map(BudgetLedgerVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/execution/summary")
    @SaCheckPermission("oa:budget:list")
    public R<BudgetExecutionSummaryVO> summary(@RequestParam("budgetId") Long budgetId,
                                               @RequestParam(value = "subjectCode", required = false) String subjectCode) {
        try {
            return R.ok(oaBudgetService.getExecutionSummary(budgetId, subjectCode));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }
}
