package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.domain.SysAuditLogEntity;
import com.cloudflow.common.audit.mapper.SysAuditLogMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.sensitive.context.SensitiveContext;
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
import com.cloudflow.oa.domain.vo.SupplierSensitiveVO;
import com.cloudflow.oa.domain.vo.SupplierVO;
import com.cloudflow.oa.service.ISupplierService;
import com.cloudflow.oa.service.impl.OaSupplierDecisionService;
import com.cloudflow.oa.service.impl.OaSupplierGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * 供应商台账与治理（分类/资质/评分/黑名单决策）统一控制器
 */
@Slf4j
@RestController
@RequestMapping("/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private static final String PERM_SUPPLIER_UNMASK = "oa:supplier:sensitive";
    private static final Set<String> UNMASK_ROLES = Set.of("admin", "super_admin", "oa_admin", "procurement_admin");

    private final ISupplierService supplierService;
    private final OaSupplierGovernanceService governanceService;
    private final OaSupplierDecisionService decisionService;
    private final SysAuditLogMapper auditLogMapper;

    // ==================== 供应商台账 ====================

    @GetMapping("/list")
    @SaCheckPermission("oa:supplier:list")
    public R<Page<SupplierVO>> list(SupplierRequest query,
                                    @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                    @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        SysSupplier entity = query == null ? new SysSupplier() : query.toEntity();
        IPage<SysSupplier> page = supplierService.queryPage(entity, pageNum, pageSize);
        Page<SupplierVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        boolean allowPlaintext = canRevealSupplier();
        List<SupplierVO> records = page.getRecords().stream().map(item -> {
            SupplierVO vo = SupplierVO.from(item);
            if (vo != null) {
                vo.setCanViewPlaintext(allowPlaintext);
            }
            return vo;
        }).toList();
        target.setRecords(records);
        return R.ok(target);
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:supplier:list")
    public R<SupplierVO> getInfo(@PathVariable("id") Long id) {
        SysSupplier supplier = supplierService.getById(id);
        if (supplier == null || !Integer.valueOf(0).equals(supplier.getDeleted())) {
            throw new ServiceException("供应商不存在", 404);
        }
        SupplierVO vo = SupplierVO.from(supplier);
        if (vo != null) {
            vo.setCanViewPlaintext(canRevealSupplier());
        }
        return R.ok(vo);
    }

    @GetMapping("/{id}/drawer")
    @SaCheckPermission("oa:supplier:list")
    public R<SupplierDrawerVO> getDrawer(@PathVariable("id") Long id) {
        SupplierDrawerVO drawer = supplierService.getSupplierDrawer(id);
        if (drawer != null && drawer.getSupplier() != null) {
            drawer.getSupplier().setCanViewPlaintext(canRevealSupplier());
        }
        return R.ok(drawer);
    }

    @GetMapping("/{id}/sensitive")
    @SaCheckPermission("oa:supplier:list")
    public R<SupplierSensitiveVO> getSensitive(@PathVariable("id") Long id) {
        SysSupplier supplier = supplierService.getById(id);
        Long tenantId = UserContext.getTenantId();
        if (supplier == null || !Integer.valueOf(0).equals(supplier.getDeleted())
                || (tenantId != null && supplier.getTenantId() != null && !Objects.equals(tenantId, supplier.getTenantId()))) {
            throw new ServiceException("供应商不存在", ErrorCodeConstants.NOT_FOUND);
        }
        if (!canRevealSupplier()) {
            writeAudit("查看供应商联系方式明文(拒绝)", "OA_SUPPLIER:" + id, "原因=角色或权限不足");
            throw new ServiceException("无权查看供应商敏感联系方式明文", ErrorCodeConstants.FORBIDDEN);
        }
        writeAudit("查看供应商联系方式明文", "OA_SUPPLIER:" + id, "字段=contactPhone,contactEmail,bankAccount,address");
        SensitiveContext.allowPlaintextForCurrentRequest();
        SupplierSensitiveVO vo = new SupplierSensitiveVO();
        vo.setSupplierId(supplier.getSupplierId());
        vo.setContactPhone(supplier.getContactPhone());
        vo.setContactEmail(supplier.getContactEmail());
        vo.setBankAccount(supplier.getBankAccount());
        vo.setAddress(supplier.getAddress());
        return R.ok(vo);
    }

    private boolean canRevealSupplier() {
        Set<String> permissions = UserContext.getPermissions();
        if (permissions != null
                && (permissions.contains("*:*:*")
                    || permissions.contains("*:*")
                    || permissions.contains("*")
                    || permissions.contains(PERM_SUPPLIER_UNMASK)
                    || permissions.contains("oa:supplier:edit")
                    || permissions.contains("oa:supplier:govern"))) {
            return true;
        }
        Set<String> roles = UserContext.getRoles();
        if (roles != null) {
            for (String role : roles) {
                if (StringUtils.hasText(role) && UNMASK_ROLES.contains(role.trim().toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void writeAudit(String action, String businessId, String detail) {
        try {
            SysAuditLogEntity entry = new SysAuditLogEntity();
            entry.setTenantId(UserContext.getTenantId());
            entry.setBizModule("oa");
            entry.setAuditName(action);
            entry.setAuditField(businessId);
            entry.setAfterVal(detail);
            entry.setHighRisk(1);
            entry.setRiskLevel("HIGH");
            entry.setCreateBy(StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system");
            entry.setCreateTime(LocalDateTime.now());
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.warn("写入供应商明文查看审计日志失败: target={}, error={}", businessId, ex.getMessage());
        }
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
