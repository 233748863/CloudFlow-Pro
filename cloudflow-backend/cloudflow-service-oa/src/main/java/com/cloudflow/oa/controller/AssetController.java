package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaAssetStocktake;
import com.cloudflow.oa.domain.SysAsset;
import com.cloudflow.oa.domain.dto.AssetCategoryRequest;
import com.cloudflow.oa.domain.dto.AssetMaintenancePlanRequest;
import com.cloudflow.oa.domain.dto.AssetMaintenanceTaskRequest;
import com.cloudflow.oa.domain.dto.AssetMovementRequest;
import com.cloudflow.oa.domain.dto.AssetRepairRequest;
import com.cloudflow.oa.domain.dto.AssetRequest;
import com.cloudflow.oa.domain.dto.AssetStocktakeCheckDTO;
import com.cloudflow.oa.domain.dto.AssetStocktakeCreateDTO;
import com.cloudflow.oa.domain.dto.AssetStocktakeQueryRequest;
import com.cloudflow.oa.domain.dto.OaDecisionDTO;
import com.cloudflow.oa.domain.vo.AssetCategoryVO;
import com.cloudflow.oa.domain.vo.AssetDepreciationScheduleVO;
import com.cloudflow.oa.domain.vo.AssetDrawerVO;
import com.cloudflow.oa.domain.vo.AssetLogVO;
import com.cloudflow.oa.domain.vo.AssetMaintenancePlanVO;
import com.cloudflow.oa.domain.vo.AssetMaintenanceTaskVO;
import com.cloudflow.oa.domain.vo.AssetMovementVO;
import com.cloudflow.oa.domain.vo.AssetRepairVO;
import com.cloudflow.oa.domain.vo.AssetStatisticsVO;
import com.cloudflow.oa.domain.vo.AssetStocktakeDetailVO;
import com.cloudflow.oa.domain.vo.AssetStocktakeVO;
import com.cloudflow.oa.domain.vo.AssetVO;
import com.cloudflow.oa.service.IAssetService;
import com.cloudflow.oa.service.OaAssetStocktakeService;
import com.cloudflow.oa.service.impl.OaAssetMaintenanceService;
import com.cloudflow.oa.service.impl.OaAssetOperationsService;
import com.cloudflow.oa.service.impl.OaAssetRegistryService;
import com.cloudflow.oa.service.impl.OaDepreciationService;
import com.cloudflow.oa.service.impl.OaRecordSupport;
import jakarta.servlet.http.HttpServletResponse;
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

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

/**
 * 固定资产台账、全生命周期与资产盘点统一控制器
 */
@RestController
@RequestMapping("/asset")
@RequiredArgsConstructor
public class AssetController {

    private final IAssetService assetService;
    private final OaAssetRegistryService registry;
    private final OaDepreciationService depreciation;
    private final OaAssetOperationsService operations;
    private final OaAssetMaintenanceService maintenance;
    private final OaAssetStocktakeService stocktakeService;

    // ==================== 固定资产台账 ====================

    @GetMapping("/list")
    @SaCheckPermission("oa:asset:list")
    public R<PageResult<AssetVO>> list(AssetRequest query, PageQuery page) {
        SysAsset entity = query == null ? new SysAsset() : query.toEntity();
        return R.ok(mapPageResult(registry.list(entity, page), AssetVO::from));
    }

    @GetMapping("/{id:\\d+}")
    @SaCheckPermission("oa:asset:list")
    public R<AssetVO> getById(@PathVariable("id") Long id) {
        return R.ok(AssetVO.from(registry.detail(id)));
    }

    @GetMapping("/by-code")
    @SaCheckPermission("oa:asset:list")
    public R<AssetVO> getByQrCode(@RequestParam("assetCode") String assetCode) {
        if (assetCode == null || assetCode.isBlank()) {
            return R.fail(400, "资产二维码或编码不能为空");
        }
        String normalized = assetCode.trim();
        if (normalized.toUpperCase().startsWith("CF-ASSET:")) {
            normalized = normalized.substring("CF-ASSET:".length()).trim();
        }
        SysAsset query = new SysAsset();
        query.setAssetCode(normalized);
        PageQuery pq = new PageQuery();
        pq.setPageNum(1);
        pq.setPageSize(5);
        PageResult<SysAsset> page = registry.list(query, pq);
        if (page == null || page.getItems() == null || page.getItems().isEmpty()) {
            return R.fail(404, "未找到对应资产编码：" + normalized);
        }
        for (SysAsset item : page.getItems()) {
            if (normalized.equalsIgnoreCase(item.getAssetCode())) {
                return R.ok(AssetVO.from(item));
            }
        }
        return R.ok(AssetVO.from(page.getItems().get(0)));
    }

    @GetMapping("/{id}/drawer")
    @SaCheckPermission("oa:asset:list")
    public R<AssetDrawerVO> getDrawer(@PathVariable("id") Long id) {
        return R.ok(assetService.getAssetDrawer(id));
    }

    @PostMapping
    @SaCheckPermission("oa:asset:add")
    @SysLog("新增资产")
    @RepeatSubmit
    public R<Long> add(@Valid @RequestBody AssetRequest request) {
        SysAsset asset = request.toEntity();
        asset.setAssetId(null);
        return R.ok(registry.saveAsset(asset));
    }

    @PutMapping
    @SaCheckPermission("oa:asset:edit")
    @SysLog("编辑资产")
    @RepeatSubmit
    public R<Long> update(@Valid @RequestBody AssetRequest request) {
        SysAsset asset = request.toEntity();
        OaRecordSupport.require(asset.getAssetId(), "资产ID不能为空");
        return R.ok(registry.saveAsset(asset));
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("oa:asset:remove")
    @SysLog("删除资产")
    public R<Void> delete(@PathVariable("id") Long id) {
        registry.removeAsset(id);
        return R.ok();
    }

    @PostMapping("/{id}/borrow")
    @SaCheckPermission("oa:asset:borrow")
    @SysLog("资产领用")
    @RepeatSubmit
    public R<Void> borrow(@PathVariable("id") Long id, @RequestParam("userId") Long userId) {
        assetService.borrowAsset(id, userId);
        return R.ok();
    }

    @PostMapping("/{id}/return")
    @SaCheckPermission("oa:asset:return")
    @SysLog("资产归还")
    @RepeatSubmit
    public R<Void> returnAsset(@PathVariable("id") Long id) {
        assetService.returnAsset(id);
        return R.ok();
    }

    @PostMapping("/{id}/repair")
    @SaCheckPermission("oa:asset:edit")
    @SysLog("资产送修")
    @RepeatSubmit
    public R<Void> repair(@PathVariable("id") Long id, @RequestParam(required = false) String remark) {
        assetService.repairAsset(id, remark);
        return R.ok();
    }

    @PostMapping("/{id}/scrap")
    @SaCheckPermission("oa:asset:edit")
    @SysLog("资产报废")
    @RepeatSubmit
    public R<Void> scrap(@PathVariable("id") Long id, @RequestParam(required = false) String remark) {
        assetService.scrapAsset(id, remark);
        return R.ok();
    }

    @GetMapping("/{id}/logs")
    @SaCheckPermission("oa:asset:list")
    public R<List<AssetLogVO>> getLogs(@PathVariable("id") Long id) {
        return R.ok(assetService.getAssetLogs(id).stream().map(AssetLogVO::from).toList());
    }

    @GetMapping("/statistics")
    @SaCheckPermission("oa:asset:list")
    public R<AssetStatisticsVO> statistics() {
        return R.ok(assetService.getStatistics());
    }

    @GetMapping("/categories")
    @SaCheckPermission("oa:asset:list")
    public R<List<AssetCategoryVO>> categories() {
        return R.ok(assetService.getAllCategories().stream().map(AssetCategoryVO::from).toList());
    }

    @GetMapping("/{id}/qrcode")
    @SaCheckPermission("oa:asset:list")
    public void getQrCode(@PathVariable("id") Long id, HttpServletResponse response) throws IOException {
        response.setContentType("image/png");
        assetService.generateQrCode(id, response.getOutputStream());
    }

    // ==================== 资产分类与全生命周期 ====================

    @PostMapping("/categories")
    @SaCheckPermission("oa:asset-category:edit")
    @SysLog("保存资产分类")
    @RepeatSubmit
    public R<Long> saveCategory(@Valid @RequestBody AssetCategoryRequest request) {
        return R.ok(registry.saveCategory(request.toEntity()));
    }

    @DeleteMapping("/categories/{id}")
    @SaCheckPermission("oa:asset-category:remove")
    @SysLog("删除资产分类")
    public R<Void> removeCategory(@PathVariable("id") Long id) {
        registry.removeCategory(id);
        return R.ok();
    }

    @GetMapping("/{id}/depreciation")
    @SaCheckPermission("oa:asset-depreciation:list")
    public R<List<AssetDepreciationScheduleVO>> schedules(@PathVariable("id") Long id) {
        return R.ok(depreciation.schedules(id).stream().map(AssetDepreciationScheduleVO::from).toList());
    }

    @GetMapping("/{id}/depreciation/preview")
    @SaCheckPermission("oa:asset-depreciation:list")
    public R<List<AssetDepreciationScheduleVO>> preview(@PathVariable("id") Long id) {
        return R.ok(depreciation.preview(id).stream().map(AssetDepreciationScheduleVO::from).toList());
    }

    @PostMapping("/{id}/depreciation/generate")
    @SaCheckPermission("oa:asset-depreciation:generate")
    @SysLog("生成折旧计划")
    @RepeatSubmit
    public R<Void> generatePlan(@PathVariable("id") Long id) {
        depreciation.generatePlan(id);
        return R.ok();
    }

    @PostMapping("/{id}/depreciation/post")
    @SaCheckPermission("oa:asset-depreciation:post")
    @SysLog("折旧过账")
    @RepeatSubmit
    public R<Integer> postDepreciation(@PathVariable("id") Long id) {
        return R.ok(depreciation.postDueAsset(id, LocalDate.now()));
    }

    @GetMapping("/depreciation/records")
    @SaCheckPermission(value = {"oa:asset:list", "oa:asset-depreciation:list"}, mode = SaMode.OR)
    public R<PageResult<AssetDepreciationScheduleVO>> pageDepreciations(
            @RequestParam(value = "periodMonth", required = false) String periodMonth,
            @RequestParam(value = "assetId", required = false) Long assetId,
            @RequestParam(value = "status", required = false) String status,
            PageQuery page) {
        return R.ok(depreciation.pageRecords(periodMonth, assetId, status, page));
    }

    @PostMapping("/depreciation/run")
    @SaCheckPermission(value = {"oa:asset-depreciation:post", "oa:asset:edit"}, mode = SaMode.OR)
    @SysLog("执行月度折旧")
    @RepeatSubmit
    public R<Integer> runDepreciation(@RequestBody(required = false) java.util.Map<String, String> payload) {
        String periodMonth = payload == null ? null : payload.get("periodMonth");
        LocalDate throughDate = (periodMonth == null || periodMonth.isBlank())
                ? LocalDate.now()
                : java.time.YearMonth.parse(periodMonth.trim()).atEndOfMonth();
        return R.ok(depreciation.postDue(throughDate));
    }

    @GetMapping("/{id}/maintenance-plans")
    @SaCheckPermission("oa:asset-maintenance:list")
    public R<List<AssetMaintenancePlanVO>> plans(@PathVariable("id") Long id) {
        return R.ok(maintenance.plans(id).stream().map(AssetMaintenancePlanVO::from).toList());
    }

    @PostMapping("/maintenance-plans")
    @SaCheckPermission("oa:asset-maintenance:edit")
    @SysLog("保存维保计划")
    @RepeatSubmit
    public R<Long> savePlan(@Valid @RequestBody AssetMaintenancePlanRequest request) {
        return R.ok(maintenance.savePlan(request.toEntity()));
    }

    @GetMapping("/{id}/maintenance-tasks")
    @SaCheckPermission("oa:asset-maintenance:list")
    public R<List<AssetMaintenanceTaskVO>> tasks(@PathVariable("id") Long id) {
        return R.ok(maintenance.tasks(id).stream().map(AssetMaintenanceTaskVO::from).toList());
    }

    @PostMapping("/maintenance-tasks/complete")
    @SaCheckPermission("oa:asset-maintenance:complete")
    @SysLog("完成维保任务")
    @RepeatSubmit
    public R<Void> completeTask(@Valid @RequestBody AssetMaintenanceTaskRequest request) {
        maintenance.completeTask(request.toEntity());
        return R.ok();
    }

    @GetMapping("/repairs")
    @SaCheckPermission(value = {"oa:asset:list", "oa:asset-repair:list"}, mode = SaMode.OR)
    public R<PageResult<AssetRepairVO>> pageRepairs(@RequestParam(value = "assetId", required = false) Long assetId,
                                                    @RequestParam(value = "status", required = false) String status,
                                                    PageQuery page) {
        return R.ok(operations.pageRepairs(assetId, status, page));
    }

    @GetMapping("/{id}/repairs")
    @SaCheckPermission("oa:asset-repair:list")
    public R<List<AssetRepairVO>> repairs(@PathVariable("id") Long id) {
        return R.ok(operations.repairs(id).stream().map(AssetRepairVO::from).toList());
    }

    @PostMapping("/repairs")
    @SaCheckPermission("oa:asset-repair:edit")
    @SysLog("保存维修单")
    @RepeatSubmit
    public R<Long> saveRepair(@Valid @RequestBody AssetRepairRequest request) {
        return R.ok(operations.saveRepair(request.toEntity()));
    }

    @PostMapping("/repairs/{id}/complete")
    @SaCheckPermission("oa:asset-repair:complete")
    @SysLog("完成维修单")
    @RepeatSubmit
    public R<Void> completeRepair(@PathVariable("id") Long id, @Valid @RequestBody OaDecisionDTO decision) {
        operations.completeRepair(id, Boolean.TRUE.equals(decision.getRepairable()), decision.getActions());
        return R.ok();
    }

    @GetMapping("/movements")
    @SaCheckPermission(value = {"oa:asset:list", "oa:asset-movement:list"}, mode = SaMode.OR)
    public R<PageResult<AssetMovementVO>> pageMovements(@RequestParam(value = "assetId", required = false) Long assetId,
                                                        @RequestParam(value = "status", required = false) String status,
                                                        PageQuery page) {
        return R.ok(operations.pageMovements(assetId, status, page));
    }

    @GetMapping("/{id}/movements")
    @SaCheckPermission("oa:asset-movement:list")
    public R<List<AssetMovementVO>> movements(@PathVariable("id") Long id) {
        return R.ok(operations.movements(id).stream().map(AssetMovementVO::from).toList());
    }

    @PostMapping("/movements")
    @SaCheckPermission("oa:asset-movement:edit")
    @SysLog("保存调拨单")
    @RepeatSubmit
    public R<Long> saveMovement(@Valid @RequestBody AssetMovementRequest request) {
        return R.ok(operations.saveMovement(request.toEntity()));
    }

    @PostMapping({"/movements/{id}/execute", "/movements/{id}/submit"})
    @SaCheckPermission("oa:asset-movement:execute")
    @SysLog("执行资产调拨")
    @RepeatSubmit
    public R<Void> executeMovement(@PathVariable("id") Long id) {
        operations.executeMovement(id);
        return R.ok();
    }

    // ==================== 固定资产盘点 ====================

    @GetMapping("/stocktake/list")
    @SaCheckPermission("oa:asset-stocktake:list")
    public R<PageResult<AssetStocktakeVO>> pageStocktake(AssetStocktakeQueryRequest query, PageQuery pageQuery) {
        OaAssetStocktake entity = query == null ? new OaAssetStocktake() : query.toEntity();
        return R.ok(stocktakeService.page(entity, pageQuery));
    }

    @GetMapping("/stocktake/{id}")
    @SaCheckPermission("oa:asset-stocktake:list")
    public R<AssetStocktakeDetailVO> stocktakeDetail(@PathVariable("id") Long id) {
        return R.ok(stocktakeService.detail(id));
    }

    @PostMapping("/stocktake")
    @SaCheckPermission("oa:asset-stocktake:add")
    @SysLog("创建固定资产盘点计划")
    @RepeatSubmit
    public R<Long> createStocktake(@Valid @RequestBody AssetStocktakeCreateDTO dto) {
        return R.ok(stocktakeService.create(dto));
    }

    @PostMapping({"/stocktake/{id}/check", "/stocktake/{id}/scan"})
    @SaCheckPermission("oa:asset-stocktake:edit")
    @SysLog("登记固定资产盘点结果")
    @RepeatSubmit
    public R<AssetStocktakeDetailVO> recordStocktakeCheck(@PathVariable("id") Long id,
                                                          @RequestBody AssetStocktakeCheckDTO dto) {
        return R.ok(stocktakeService.recordCheck(id, dto));
    }

    @PostMapping({"/stocktake/{id}/finalize", "/stocktake/{id}/complete"})
    @SaCheckPermission("oa:asset-stocktake:edit")
    @SysLog("完成固定资产盘点")
    @RepeatSubmit
    public R<AssetStocktakeDetailVO> finalizeStocktake(@PathVariable("id") Long id) {
        return R.ok(stocktakeService.finalizeStocktake(id));
    }

    private <S, T> PageResult<T> mapPageResult(PageResult<S> source, Function<S, T> mapper) {
        if (source == null) {
            return new PageResult<>(List.of(), 0L, 1, 10);
        }
        List<T> items = source.getItems() == null
                ? List.of()
                : source.getItems().stream().map(mapper).toList();
        return new PageResult<>(items, source.getTotal(), source.getPageNum(), source.getPageSize());
    }
}
