package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmReceiptRecord;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.CrmSalesTarget;
import com.cloudflow.crm.domain.dto.CrmReceiptRecordSaveDTO;
import com.cloudflow.crm.domain.dto.CrmReceivableConfirmDTO;
import com.cloudflow.crm.domain.dto.CrmReceivableQueryDTO;
import com.cloudflow.crm.domain.dto.CrmReceivableSaveDTO;
import com.cloudflow.crm.domain.dto.CrmReceivableWriteoffDTO;
import com.cloudflow.crm.domain.dto.CrmSalesTargetQueryDTO;
import com.cloudflow.crm.domain.dto.CrmSalesTargetWriteDTO;
import com.cloudflow.crm.domain.vo.CrmReceiptRecordVO;
import com.cloudflow.crm.domain.vo.CrmReceivableAgingBucketVO;
import com.cloudflow.crm.domain.vo.CrmReceivableVO;
import com.cloudflow.crm.domain.vo.CrmSalesTargetPreviewVO;
import com.cloudflow.crm.domain.vo.CrmSalesTargetVO;
import com.cloudflow.crm.mapper.CrmCommissionMapper;
import com.cloudflow.crm.service.ICrmReceivableService;
import com.cloudflow.crm.service.ICrmSalesTargetService;
import com.cloudflow.crm.service.deal.CrmCommissionService;
import com.cloudflow.crm.service.deal.CrmCommissionService.Confirmation;
import com.cloudflow.crm.service.deal.CrmCommissionService.Options;
import com.cloudflow.crm.service.deal.CrmCommissionService.PostResult;
import com.cloudflow.crm.service.deal.CrmCommissionService.Posting;
import com.cloudflow.crm.service.receivable.CrmReceiptRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@SaCheckLogin
@RequiredArgsConstructor
public class CrmReceivableController {

    private final ICrmReceivableService crmReceivableService;
    private final CrmReceiptRecordService crmReceiptRecordService;
    private final CrmCommissionService commissions;
    private final ICrmSalesTargetService crmSalesTargetService;

    @GetMapping("/receivable/list")
    @SaCheckPermission("crm:receivable:list")
    public R<PageResult<CrmReceivableVO>> list(CrmReceivableQueryDTO query, PageQuery pageQuery) {
        return R.ok(crmReceivableService.queryVoPage(query == null ? new CrmReceivable() : query.toEntity(), pageQuery));
    }

    @GetMapping("/receivable/{id}")
    @SaCheckPermission("crm:receivable:list")
    public R<CrmReceivableVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(crmReceivableService.getReceivableDetail(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/receivable/aging")
    @SaCheckPermission("crm:receivable:list")
    public R<List<CrmReceivableAgingBucketVO>> aging() {
        return R.ok(crmReceivableService.getAgingBuckets());
    }

    @SysLog("新增CRM回款计划")
    @RepeatSubmit
    @PostMapping("/receivable")
    @SaCheckPermission("crm:receivable:add")
    public R<Void> add(@RequestBody CrmReceivableSaveDTO receivable) {
        try {
            return R.result(crmReceivableService.createReceivable(receivable == null ? null : receivable.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM回款计划")
    @PutMapping("/receivable")
    @SaCheckPermission("crm:receivable:edit")
    public R<Void> edit(@RequestBody CrmReceivableSaveDTO receivable) {
        try {
            return R.result(crmReceivableService.updateReceivable(receivable == null ? null : receivable.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认CRM回款")
    @RepeatSubmit
    @PostMapping({"/receivable/{id}/confirm", "/receivable/{id}/confirm-receipt"})
    @SaCheckPermission("crm:receivable:confirm")
    public R<Void> confirm(@PathVariable("id") Long id, @RequestBody(required = false) CrmReceivableConfirmDTO dto) {
        try {
            return R.result(crmReceivableService.confirmReceipt(id, dto == null ? null : dto.version()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping({"/receivable/{id}/receipts", "/receivable/{id}/receipt-records"})
    @SaCheckPermission("crm:receivable:list")
    public R<List<CrmReceiptRecordVO>> listReceipts(@PathVariable("id") Long id) {
        List<CrmReceiptRecord> records = crmReceiptRecordService.listByReceivableId(id);
        return R.ok(records.stream().map(CrmReceiptRecordVO::from).toList());
    }

    @SysLog("登记分批回款记录")
    @RepeatSubmit
    @PostMapping({"/receivable/{id}/receipts", "/receivable/{id}/receipt-records"})
    @SaCheckPermission("crm:receivable:confirm")
    public R<CrmReceiptRecordVO> registerReceipt(@PathVariable("id") Long id, @RequestBody CrmReceiptRecordSaveDTO dto) {
        CrmReceiptRecord saved = crmReceiptRecordService.registerReceipt(id, dto == null ? null : dto.toEntity());
        return R.ok(CrmReceiptRecordVO.from(saved));
    }

    @SysLog("核销CRM应收款")
    @RepeatSubmit
    @PostMapping("/receivable/{id}/writeoff")
    @SaCheckPermission("crm:receivable:confirm")
    public R<Void> writeoff(@PathVariable("id") Long id, @RequestBody CrmReceivableWriteoffDTO dto) {
        try {
            return R.result(crmReceivableService.writeoffReceivable(id, dto));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("绑定CRM回款发票")
    @RepeatSubmit
    @PostMapping("/receivable/{id}/bind-invoice/{invoiceId}")
    @SaCheckPermission("crm:receivable:bind-invoice")
    public R<Void> bindInvoice(@PathVariable("id") Long id, @PathVariable("invoiceId") Long invoiceId) {
        try {
            return R.result(crmReceivableService.bindInvoice(id, invoiceId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM回款计划")
    @DeleteMapping("/receivable/{ids}")
    @SaCheckPermission("crm:receivable:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(crmReceivableService.removeReceivables(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== Commission ====================

    @GetMapping("/commission/options")
    @SaCheckPermission("crm:commission:manage")
    public R<Options> commissionOptions() {
        return R.ok(commissions.options());
    }

    @GetMapping("/commission/records")
    @SaCheckPermission("crm:deal-allocation:list")
    public R<PageResult<CrmCommissionMapper.Row>> commissionRecords(
            @RequestParam(value = "eventType", required = false) String eventType,
            @RequestParam(value = "bizType", required = false) String bizType,
            @RequestParam(value = "currency", required = false) String currency,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        CrmCommissionMapper.Filters filters = new CrmCommissionMapper.Filters(null, null, currency, eventType, bizType, null);
        Page<CrmCommissionMapper.Row> page = commissions.list(filters, pageNum, pageSize);
        return R.ok(new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @PostMapping("/commission/confirm")
    @RepeatSubmit
    @SysLog(value = "核定到账销售提成", logParams = false)
    @SaCheckPermission("crm:commission:manage")
    public R<Void> confirmCommission(@RequestBody Confirmation request) {
        commissions.confirm(request);
        return R.ok();
    }

    @PostMapping("/commission/post")
    @RepeatSubmit
    @SysLog(value = "传送已核定销售提成", logParams = false)
    @SaCheckPermission("crm:commission:manage")
    public R<PostResult> postCommission(@RequestBody Posting request) {
        return R.ok(commissions.post(request));
    }

    // ==================== Sales Target ====================

    @GetMapping("/sales-target/list")
    @SaCheckPermission("crm:sales-target:list")
    public R<PageResult<CrmSalesTargetVO>> listSalesTargets(CrmSalesTargetQueryDTO query, PageQuery pageQuery) {
        return R.ok(crmSalesTargetService.queryPage(query == null ? new CrmSalesTarget() : query.toEntity(), pageQuery));
    }

    @GetMapping("/sales-target/{id}")
    @SaCheckPermission("crm:sales-target:list")
    public R<CrmSalesTargetVO> getSalesTarget(@PathVariable("id") Long id) {
        return R.ok(crmSalesTargetService.detail(id));
    }

    @GetMapping("/sales-target/creation/{requestKey}")
    @SaCheckPermission("crm:sales-target:list")
    public R<CrmSalesTargetVO> getSalesTargetCreation(@PathVariable("requestKey") String requestKey) {
        return R.ok(crmSalesTargetService.creation(requestKey));
    }

    @PostMapping("/sales-target/preview")
    @SaCheckPermission("crm:sales-target:list")
    @RepeatSubmit.Disabled
    public R<CrmSalesTargetPreviewVO> previewSalesTarget(@RequestBody CrmSalesTargetWriteDTO request) {
        return R.ok(crmSalesTargetService.preview(request));
    }

    @SysLog("新增CRM销售目标")
    @RepeatSubmit.Disabled
    @PostMapping("/sales-target")
    @SaCheckPermission("crm:sales-target:add")
    public R<CrmSalesTargetVO> addSalesTarget(@RequestBody CrmSalesTargetWriteDTO request) {
        return R.ok(crmSalesTargetService.createSalesTarget(request));
    }

    @SysLog("修改CRM销售目标")
    @PutMapping("/sales-target")
    @SaCheckPermission("crm:sales-target:edit")
    public R<CrmSalesTargetVO> editSalesTarget(@RequestBody CrmSalesTargetWriteDTO request) {
        return R.ok(crmSalesTargetService.updateSalesTarget(request));
    }

    @SysLog("删除CRM销售目标")
    @DeleteMapping("/sales-target/{ids}")
    @SaCheckPermission("crm:sales-target:remove")
    public R<Void> removeSalesTargets(@PathVariable("ids") List<Long> ids, @RequestParam("versions") List<Integer> versions) {
        crmSalesTargetService.removeSalesTargets(ids, versions);
        return R.ok();
    }
}
