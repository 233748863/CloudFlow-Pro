package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.SysConsumable;
import com.cloudflow.oa.domain.dto.ConsumableCommands;
import com.cloudflow.oa.domain.dto.ConsumableQuery;
import com.cloudflow.oa.domain.dto.ConsumableReplenishmentSuggestionDTO;
import com.cloudflow.oa.domain.vo.ConsumableResults;
import com.cloudflow.oa.service.IConsumableService;
import com.cloudflow.oa.service.impl.ConsumableInventoryService;
import com.cloudflow.oa.service.impl.ConsumableMaintenanceService;
import com.cloudflow.oa.service.impl.ConsumableReadService;
import com.cloudflow.oa.service.impl.ConsumableRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 耗材管理统一控制器（主数据 + 库存台账 + 领用申请 + 统计报表）
 */
@RestController
@RequestMapping("/consumable")
@RequiredArgsConstructor
public class ConsumableController {

    private final IConsumableService consumableService;
    private final ConsumableInventoryService inventory;
    private final ConsumableReadService reads;
    private final ConsumableMaintenanceService maintenance;
    private final ConsumableRequestService requests;

    // ==================== 耗材主数据与补货 ====================

    @GetMapping("/list")
    @SaCheckPermission("oa:consumable:list")
    public R<PageResult<ConsumableResults.MaterialView>> list(ConsumableQuery query) {
        int pageNum = query.getPageNum() == null ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null ? 10 : query.getPageSize();
        IPage<SysConsumable> page = consumableService.queryPage(query, pageNum, pageSize);
        List<ConsumableResults.MaterialView> items = page.getRecords().stream()
                .map(reads::materialView)
                .toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:consumable:list")
    public R<ConsumableResults.MaterialView> getInfo(@PathVariable Long id) {
        return R.ok(reads.stock(id));
    }

    @PostMapping
    @SaCheckPermission("oa:consumable:add")
    @RepeatSubmit
    @SysLog("新增耗材")
    public R<Void> add(@RequestBody ConsumableCommands.MasterData command) {
        consumableService.createMaterial(command);
        return R.ok();
    }

    @PutMapping
    @SaCheckPermission("oa:consumable:edit")
    @RepeatSubmit
    @SysLog("修改耗材")
    public R<Void> edit(@RequestBody ConsumableCommands.MasterData command) {
        consumableService.editMaterial(command);
        return R.ok();
    }

    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:consumable:remove")
    @SysLog("删除耗材")
    public R<Void> remove(@PathVariable List<Long> ids) {
        consumableService.deleteMaterials(ids);
        return R.ok();
    }

    @GetMapping("/low-stock")
    @SaCheckPermission("oa:consumable:list")
    public R<List<ConsumableResults.MaterialView>> lowStock() {
        return R.ok(consumableService.getLowStockList().stream().map(reads::materialView).toList());
    }

    @GetMapping("/replenishment-suggestions")
    @SaCheckPermission("oa:consumable:list")
    public R<List<ConsumableReplenishmentSuggestionDTO>> replenishmentSuggestions() {
        return R.ok(consumableService.getReplenishmentSuggestions());
    }

    @PostMapping("/{id}/add-stock")
    @SaCheckPermission("oa:consumable:add-stock")
    @RepeatSubmit.Disabled
    @SysLog("耗材入库")
    public R<ConsumableResults.StockPosting> addStock(@PathVariable Long id, @RequestBody ConsumableCommands.Stock command) {
        return R.ok(inventory.inbound(id, command));
    }

    // ==================== 库存台账与盘点调整 ====================

    @GetMapping("/ledger/list")
    @SaCheckPermission("oa:consumable-ledger:list")
    public R<PageResult<ConsumableResults.LedgerView>> ledgerList(ConsumableQuery query) {
        return R.ok(reads.ledgerPage(query));
    }

    @GetMapping("/ledger/{ledgerId}")
    @SaCheckPermission("oa:consumable-ledger:list")
    public R<ConsumableResults.LedgerView> ledgerDetail(@PathVariable Long ledgerId) {
        return R.ok(reads.ledger(ledgerId));
    }

    @PostMapping("/ledger/{ledgerId}/reverse")
    @SaCheckPermission("oa:consumable-ledger:reverse")
    @RepeatSubmit.Disabled
    @SysLog("耗材台账整笔冲正")
    public R<ConsumableResults.StockPosting> reverse(@PathVariable Long ledgerId, @RequestBody ConsumableCommands.Reverse command) {
        return R.ok(inventory.reverse(ledgerId, command));
    }

    @PostMapping("/{id}/adjust")
    @SaCheckPermission("oa:consumable:adjust")
    @RepeatSubmit.Disabled
    @SysLog("耗材盘盈盘亏")
    public R<ConsumableResults.StockPosting> adjust(@PathVariable Long id, @RequestBody ConsumableCommands.Adjustment command) {
        return R.ok(inventory.adjust(id, command));
    }

    @PostMapping("/{id}/scrap")
    @SaCheckPermission("oa:consumable:scrap")
    @RepeatSubmit.Disabled
    @SysLog("耗材报废")
    public R<ConsumableResults.StockPosting> scrap(@PathVariable Long id, @RequestBody ConsumableCommands.Stock command) {
        return R.ok(inventory.scrap(id, command));
    }

    @PostMapping("/{id}/return")
    @SaCheckPermission("oa:consumable:return")
    @RepeatSubmit.Disabled
    @SysLog("耗材实物退回")
    public R<ConsumableResults.StockPosting> returnStock(@PathVariable Long id, @RequestBody ConsumableCommands.ReturnStock command) {
        return R.ok(inventory.returnStock(id, command));
    }

    @PostMapping("/{id}/recalculate")
    @SaCheckPermission("oa:consumable-ledger:recalculate")
    @RepeatSubmit.Disabled
    @SysLog("耗材库存核对重算")
    public R<ConsumableResults.Recalculation> recalculate(@PathVariable Long id, @RequestBody ConsumableCommands.Recalculate command) {
        return R.ok(maintenance.recalculate(id, command));
    }

    @GetMapping("/reports/stock")
    @SaCheckPermission("oa:consumable-report:list")
    public R<PageResult<ConsumableResults.ReportRow>> stockReport(ConsumableQuery query) {
        return R.ok(reads.stockReport(query));
    }

    @GetMapping("/reports/usage")
    @SaCheckPermission("oa:consumable-report:list")
    public R<PageResult<ConsumableResults.ReportRow>> usageReport(ConsumableQuery query) {
        return R.ok(reads.usageReport(query));
    }

    @GetMapping("/reports/cost")
    @SaCheckPermission({"oa:consumable-report:list", "oa:consumable-report:cost"})
    public R<PageResult<ConsumableResults.ReportRow>> costReport(ConsumableQuery query) {
        return R.ok(reads.costReport(query));
    }

    // ==================== 耗材领用申请与发料 ====================

    @GetMapping("/request/catalog")
    @SaCheckPermission("oa:consumable-request:lookup")
    public R<PageResult<ConsumableResults.CatalogItem>> catalog(ConsumableQuery query) {
        return R.ok(reads.catalog(query));
    }

    @GetMapping("/request/categories")
    @SaCheckPermission(value = {"oa:consumable-request:lookup", "oa:consumable:list"}, mode = SaMode.OR)
    public R<List<ConsumableResults.Category>> categories() {
        return R.ok(reads.categories());
    }

    @GetMapping("/request/list")
    @SaCheckPermission("oa:consumable-request:list")
    public R<PageResult<ConsumableResults.RequestSummaryView>> requestList(ConsumableQuery query) {
        return R.ok(requests.page(query, "SELF"));
    }

    @GetMapping("/request/department-list")
    @SaCheckPermission("oa:consumable-request:dept-list")
    public R<PageResult<ConsumableResults.RequestSummaryView>> departmentRequestList(ConsumableQuery query) {
        return R.ok(requests.page(query, "DEPARTMENT"));
    }

    @GetMapping("/request/dispatch-list")
    @SaCheckPermission("oa:consumable-request:dispatch")
    public R<PageResult<ConsumableResults.RequestSummaryView>> dispatchRequestList(ConsumableQuery query) {
        return R.ok(requests.page(query, "DISPATCH"));
    }

    @GetMapping("/request/{id}")
    @SaCheckPermission("oa:consumable-request:query")
    public R<ConsumableResults.RequestView> requestDetail(@PathVariable Long id) {
        return R.ok(requests.detail(id, false));
    }

    @GetMapping("/request/{id}/dispatch-detail")
    @SaCheckPermission("oa:consumable-request:dispatch")
    public R<ConsumableResults.RequestView> dispatchDetail(@PathVariable Long id) {
        return R.ok(requests.detail(id, true));
    }

    @PostMapping("/request")
    @SaCheckPermission("oa:consumable-request:add")
    @RepeatSubmit.Disabled
    @SysLog("新建耗材领用申请")
    public R<ConsumableResults.RequestResult> createRequest(@RequestBody ConsumableCommands.CreateRequest command) {
        return R.ok(requests.create(command));
    }

    @PutMapping("/request/{id}")
    @SaCheckPermission("oa:consumable-request:edit")
    @RepeatSubmit
    @SysLog("编辑耗材领用申请")
    public R<ConsumableResults.RequestResult> editRequest(@PathVariable Long id, @RequestBody ConsumableCommands.EditRequest command) {
        return R.ok(requests.edit(id, command));
    }

    @PostMapping("/request/{id}/submit")
    @SaCheckPermission("oa:consumable-request:submit")
    @RepeatSubmit.Disabled
    @SysLog("提交耗材领用审批")
    public R<ConsumableResults.RequestResult> submitRequest(@PathVariable Long id, @RequestBody ConsumableCommands.Submit command) {
        return R.ok(requests.submit(id, command));
    }

    @PostMapping("/request/{id}/cancel")
    @SaCheckPermission("oa:consumable-request:cancel")
    @RepeatSubmit.Disabled
    @SysLog("取消耗材领用申请")
    public R<ConsumableResults.RequestResult> cancelRequest(@PathVariable Long id, @RequestBody ConsumableCommands.Cancel command) {
        return R.ok(requests.cancel(id, command));
    }

    @PostMapping("/request/{id}/issue")
    @SaCheckPermission({"oa:consumable-request:dispatch", "oa:consumable-request:issue"})
    @RepeatSubmit.Disabled
    @SysLog("耗材领用分批发料")
    public R<ConsumableResults.IssueResult> issueRequest(@PathVariable Long id, @RequestBody ConsumableCommands.Issue command) {
        return R.ok(requests.issue(id, command));
    }
}
