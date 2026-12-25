package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.SysSupplier;
import com.cloudflow.oa.domain.dto.OaDecisionDTO;
import com.cloudflow.oa.domain.dto.SupplierCategoryRequest;
import com.cloudflow.oa.domain.dto.SupplierDecisionDTO;
import com.cloudflow.oa.domain.dto.SupplierQualificationRequest;
import com.cloudflow.oa.domain.dto.SupplierRequest;
import com.cloudflow.oa.domain.dto.SupplierScorecardRequest;
import com.cloudflow.oa.domain.vo.SupplierCategoryVO;
import com.cloudflow.oa.domain.vo.SupplierDrawerVO;
import com.cloudflow.oa.domain.vo.SupplierQualificationVO;
import com.cloudflow.oa.domain.vo.SupplierScoreCriteriaVO;
import com.cloudflow.oa.domain.vo.SupplierScorecardVO;
import com.cloudflow.oa.domain.vo.SupplierVO;
import com.cloudflow.oa.service.ISupplierService;
import com.cloudflow.oa.service.impl.OaSupplierDecisionService;
import com.cloudflow.oa.service.impl.OaSupplierGovernanceService;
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
import java.util.function.Function;

/**
 * 供应商台账与治理（分类/资质/评分/黑名单决策）统一控制器
 */
@RestController
@RequestMapping("/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private final ISupplierService supplierService;
    private final OaSupplierGovernanceService governanceService;
    private final OaSupplierDecisionService decisionService;

    // ==================== 供应商台账 ====================

    @GetMapping("/list")
    @SaCheckPermission("oa:supplier:list")
    public R<Page<SupplierVO>> list(SupplierRequest query,
                                    @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                    @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        SysSupplier entity = query == null ? new SysSupplier() : query.toEntity();
        IPage<SysSupplier> page = supplierService.queryPage(entity, pageNum, pageSize);
        Page<SupplierVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        target.setRecords(page.getRecords().stream().map(SupplierVO::from).toList());
        return R.ok(target);
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:supplier:list")
    public R<SupplierVO> getInfo(@PathVariable("id") Long id) {
        SysSupplier supplier = supplierService.getById(id);
        if (supplier == null || !Integer.valueOf(0).equals(supplier.getDeleted())) {
            throw new ServiceException("供应商不存在", 404);
        }
        return R.ok(SupplierVO.from(supplier));
    }

    @GetMapping("/{id}/drawer")
    @SaCheckPermission("oa:supplier:list")
    public R<SupplierDrawerVO> getDrawer(@PathVariable("id") Long id) {
        return R.ok(supplierService.getSupplierDrawer(id));
    }

    @SysLog("新增供应商")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:supplier:add")
    public R<Void> add(@RequestBody SupplierRequest request) {
        if (!supplierService.createSupplier(request.toEntity())) {
            throw new ServiceException("创建失败", 409);
        }
        return R.ok();
    }

    @SysLog("修改供应商")
    @PutMapping
    @SaCheckPermission("oa:supplier:edit")
    public R<Void> edit(@RequestBody SupplierRequest request) {
        if (!supplierService.updateSupplier(request.toEntity())) {
            throw new ServiceException("更新失败", 409);
        }
        return R.ok();
    }

    @SysLog("删除供应商")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:supplier:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        supplierService.removeSuppliers(ids);
        return R.ok();
    }

    // ==================== 供应商治理 ====================

    @PostMapping("/{id}/decisions")
    @SaCheckPermission("oa:supplier:govern")
    @SysLog("提交供应商治理审批")
    @RepeatSubmit
    public R<Void> submitDecision(@PathVariable("id") Long id, @Valid @RequestBody SupplierDecisionDTO request) {
        decisionService.submitDecision(id, request);
        return R.ok();
    }

    @GetMapping("/categories")
    @SaCheckPermission("oa:supplier:list")
    public R<List<SupplierCategoryVO>> categories() {
        return R.ok(governanceService.categories().stream().map(SupplierCategoryVO::from).toList());
    }

    @PostMapping("/categories")
    @SaCheckPermission("oa:supplier-category:edit")
    @SysLog("保存供应商分类")
    @RepeatSubmit
    public R<Long> saveCategory(@Valid @RequestBody SupplierCategoryRequest request) {
        return R.ok(governanceService.saveCategory(request.toEntity()));
    }

    @DeleteMapping("/categories/{id}")
    @SaCheckPermission("oa:supplier-category:remove")
    @SysLog("删除供应商分类")
    public R<Void> removeCategory(@PathVariable("id") Long id) {
        governanceService.removeCategory(id);
        return R.ok();
    }

    @GetMapping("/{id}/qualifications")
    @SaCheckPermission("oa:supplier:list")
    public R<List<SupplierQualificationVO>> qualifications(@PathVariable("id") Long id) {
        return R.ok(governanceService.qualifications(id).stream().map(SupplierQualificationVO::from).toList());
    }

    @PostMapping("/qualifications")
    @SaCheckPermission("oa:supplier-qualification:edit")
    @SysLog("保存供应商资质")
    @RepeatSubmit
    public R<Long> saveQualification(@Valid @RequestBody SupplierQualificationRequest request) {
        return R.ok(governanceService.saveQualification(request.toEntity()));
    }

    @PostMapping("/qualifications/{id}/verify")
    @SaCheckPermission("oa:supplier-qualification:verify")
    @SysLog("核验供应商资质")
    @RepeatSubmit
    public R<Void> verifyQualification(@PathVariable("id") Long id, @Valid @RequestBody OaDecisionDTO decision) {
        governanceService.verifyQualification(id, Boolean.TRUE.equals(decision.getAccepted()), decision.getReason());
        return R.ok();
    }

    @GetMapping("/scorecards")
    @SaCheckPermission("oa:supplier-score:list")
    public R<PageResult<SupplierScorecardVO>> scorecards(@RequestParam(required = false) Long supplierId,
                                                         PageQuery page) {
        return R.ok(mapPageResult(governanceService.scorecards(supplierId, page), SupplierScorecardVO::from));
    }

    @GetMapping("/scorecards/{id}/criteria")
    @SaCheckPermission("oa:supplier-score:list")
    public R<List<SupplierScoreCriteriaVO>> criteria(@PathVariable("id") Long id) {
        return R.ok(governanceService.criteria(id).stream().map(SupplierScoreCriteriaVO::from).toList());
    }

    @PostMapping("/scorecards")
    @SaCheckPermission("oa:supplier-score:edit")
    @SysLog("保存供应商评分")
    @RepeatSubmit
    public R<Long> saveScorecard(@Valid @RequestBody SupplierScorecardRequest request) {
        return R.ok(governanceService.saveScorecard(request.toDTO()));
    }

    @PostMapping("/scorecards/{id}/confirm")
    @SaCheckPermission("oa:supplier-score:confirm")
    @SysLog("确认供应商评分")
    @RepeatSubmit
    public R<Void> confirmScorecard(@PathVariable("id") Long id) {
        governanceService.confirmScorecard(id);
        return R.ok();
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
