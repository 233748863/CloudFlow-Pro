package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.excel.utils.ExcelUtil;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.message.api.MessageChannelReadiness;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.dto.ConsumableQuery;
import com.cloudflow.oa.domain.dto.PurchaseFromSuggestionDTO;
import com.cloudflow.oa.domain.dto.PurchaseReceiptDTO;
import com.cloudflow.oa.domain.dto.PurchaseRequestInput;
import com.cloudflow.oa.domain.dto.QuotationSaveRequest;
import com.cloudflow.oa.domain.dto.RfqAwardDTO;
import com.cloudflow.oa.domain.dto.RfqInviteDTO;
import com.cloudflow.oa.domain.dto.RfqSaveRequest;
import com.cloudflow.oa.domain.export.RfqComparisonExportVo;
import com.cloudflow.oa.domain.vo.ConsumableResults;
import com.cloudflow.oa.domain.vo.PurchasePaymentSummaryVO;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import com.cloudflow.oa.domain.vo.PurchaseRfqDetailVO;
import com.cloudflow.oa.domain.vo.PurchaseRfqSupplierVO;
import com.cloudflow.oa.domain.vo.PurchaseRfqVO;
import com.cloudflow.oa.domain.vo.SupplierQuotationDetailVO;
import com.cloudflow.oa.domain.vo.SupplierQuotationVO;
import com.cloudflow.oa.domain.vo.ThreeWayMatchVO;
import com.cloudflow.oa.service.IPurchaseRequestService;
import com.cloudflow.oa.service.impl.ConsumablePurchaseService;
import com.cloudflow.oa.service.impl.OaPrivateFileStorageService;
import com.cloudflow.oa.service.impl.OaQuotationFileService;
import com.cloudflow.oa.service.impl.OaQuotationService;
import com.cloudflow.oa.service.impl.OaBusinessRuleService;
import com.cloudflow.oa.service.impl.OaRfqAwardService;
import com.cloudflow.oa.service.impl.OaRfqComparisonService;
import com.cloudflow.oa.service.impl.OaRfqInvitationService;
import com.cloudflow.oa.service.impl.OaRfqService;
import com.cloudflow.oa.service.impl.OaThreeWayMatchService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

/**
 * 行政采购申请与询比价（RFQ）统一控制器
 */
@RestController
@RequiredArgsConstructor
public class ProcurementController {

    private final IPurchaseRequestService purchaseRequestService;
    private final ConsumablePurchaseService consumablePurchases;
    private final OaRfqService rfqs;
    private final OaQuotationService quotations;
    private final OaQuotationFileService files;
    private final OaRfqComparisonService comparisons;
    private final OaRfqAwardService awards;
    private final OaRfqInvitationService invitations;
    private final OaPrivateFileStorageService privateFiles;
    private final OaThreeWayMatchService threeWayMatchService;

    public record DeadlineRequest(LocalDate deadline) { }

    public record EndRequest(boolean failed, String reason) { }

    public record DeclineRequest(Long supplierId, String reason) { }

    public record ConsumableRequest(Long consumableId) { }

    public record VersionRequest(@NotNull Integer version) { }

    // ==================== 行政采购申请 ====================

    @GetMapping("/purchase/request/list")
    @SaCheckPermission("oa:purchase:list")
    public R<Page<PurchaseRequestVO>> listPurchases(@RequestParam(defaultValue = "1") Integer pageNum,
                                                    @RequestParam(defaultValue = "10") Integer pageSize,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) Long supplierId,
                                                    @RequestParam(required = false) Long userId) {
        Page<BizPurchaseRequest> page = purchaseRequestService.queryPage(pageNum, pageSize, status, supplierId, userId);
        Page<PurchaseRequestVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        target.setRecords(page.getRecords().stream().map(PurchaseRequestVO::from).toList());
        return R.ok(target);
    }

    @GetMapping("/purchase/request/{id}")
    @SaCheckPermission("oa:purchase:list")
    public R<PurchaseRequestVO> getPurchaseInfo(@PathVariable("id") Long id) {
        PurchaseRequestVO purchase = purchaseRequestService.getAccessibleRequestWithItems(id);
        if (purchase == null || !Integer.valueOf(0).equals(purchase.getDeleted())) {
            return R.fail("采购申请不存在");
        }
        return R.ok(purchase);
    }

    @SysLog("新增采购申请")
    @RepeatSubmit
    @PostMapping("/purchase/request")
    @SaCheckPermission("oa:purchase:add")
    public R<Void> addPurchase(@RequestBody PurchaseRequestInput request) {
        try {
            return purchaseRequestService.createPurchase(request.toEntity(), request.toItemEntities()) ? R.ok() : R.fail("创建失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("补货建议生成采购草稿")
    @RepeatSubmit
    @PostMapping("/purchase/request/from-suggestion")
    @SaCheckPermission("oa:purchase:add")
    public R<PurchaseRequestVO> createPurchaseFromSuggestion(@RequestBody PurchaseFromSuggestionDTO dto) {
        try {
            return R.ok(purchaseRequestService.createFromSuggestion(dto));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改采购申请")
    @PutMapping("/purchase/request")
    @SaCheckPermission("oa:purchase:edit")
    public R<Void> editPurchase(@RequestBody PurchaseRequestInput request) {
        try {
            return purchaseRequestService.updatePurchase(request.toEntity(), request.toItemEntities()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除采购申请")
    @DeleteMapping("/purchase/request/{ids}")
    @SaCheckPermission("oa:purchase:remove")
    public R<Void> removePurchases(@PathVariable("ids") Long[] ids) {
        for (Long id : ids) {
            purchaseRequestService.deleteDraft(id);
        }
        return R.ok();
    }

    @SysLog("提交采购申请")
    @RepeatSubmit
    @PostMapping("/purchase/request/submit/{id}")
    @SaCheckPermission("oa:purchase:submit")
    public R<Void> submitPurchase(@PathVariable("id") Long id) {
        try {
            return purchaseRequestService.submitPurchase(id) ? R.ok() : R.fail("提交失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("采购分批入库")
    @RepeatSubmit.Disabled
    @PostMapping("/purchase/request/{id}/receipt")
    @SaCheckPermission("oa:purchase:receipt")
    public ResponseEntity<R<ConsumableResults.StockPosting>> receivePurchase(@PathVariable("id") Long id,
                                                                             @RequestBody PurchaseReceiptDTO receipt) {
        try {
            return ResponseEntity.ok(R.ok(purchaseRequestService.receivePurchase(id, receipt)));
        } catch (IllegalArgumentException exception) {
            return ConsumableExceptionHandler.rejection(exception);
        }
    }

    @SysLog("采购生成付款申请")
    @RepeatSubmit
    @PostMapping("/purchase/request/{id}/create-payment")
    @SaCheckPermission("oa:purchase:create-payment")
    public R<PurchasePaymentSummaryVO> createPurchasePayment(@PathVariable("id") Long id) {
        try {
            return R.ok(PurchasePaymentSummaryVO.from(purchaseRequestService.createPaymentRequest(id)));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/purchase/request/{id}/receipts")
    @SaCheckPermission("oa:purchase:list")
    public R<PageResult<ConsumableResults.PurchaseReceiptView>> listPurchaseReceipts(@PathVariable("id") Long id,
                                                                                     ConsumableQuery query) {
        return R.ok(consumablePurchases.receipts(id, query));
    }

    @GetMapping("/purchase/request/{id}/three-way-match")
    @SaCheckPermission("oa:purchase:list")
    public R<ThreeWayMatchVO> getPurchaseThreeWayMatch(@PathVariable("id") Long id) {
        purchaseRequestService.getAccessibleRequestWithItems(id);
        return R.ok(threeWayMatchService.evaluate(id));
    }

    // ==================== 采购询比价 (RFQ) ====================

    @GetMapping({"/rfq", "/rfq/list"})
    @SaCheckPermission("oa:rfq:list")
    public R<PageResult<PurchaseRfqVO>> pageRfqs(@RequestParam(required = false) String title,
                                                 @RequestParam(required = false) String status,
                                                 PageQuery page) {
        return R.ok(mapPageResult(rfqs.page(title, status, page), PurchaseRfqVO::from));
    }

    @GetMapping("/rfq/{id}")
    @SaCheckPermission("oa:rfq:list")
    public R<PurchaseRfqDetailVO> getRfqDetail(@PathVariable("id") Long id) {
        return R.ok(PurchaseRfqDetailVO.from(rfqs.detail(id)));
    }

    @PostMapping("/rfq")
    @SaCheckPermission("oa:rfq:edit")
    @RepeatSubmit
    @SysLog("保存询价单")
    public R<Long> saveRfq(@RequestBody RfqSaveRequest request) {
        return R.ok(rfqs.save(request.toDTO()));
    }

    @PostMapping("/rfq/from-purchase/{purchaseId}")
    @SaCheckPermission("oa:rfq:edit")
    @RepeatSubmit
    @SysLog("从采购申请创建询价")
    public R<Long> createRfqFromPurchase(@PathVariable("purchaseId") Long purchaseId,
                                         @RequestBody DeadlineRequest request) {
        return R.ok(rfqs.createFromPurchase(purchaseId, request.deadline()));
    }

    @GetMapping("/rfq/{id}/suppliers")
    @SaCheckPermission("oa:rfq:list")
    public R<List<PurchaseRfqSupplierVO>> listRfqSuppliers(@PathVariable("id") Long id) {
        return R.ok(rfqs.invitations(id).stream().map(PurchaseRfqSupplierVO::from).toList());
    }

    @PostMapping("/rfq/{id}/invite")
    @SaCheckPermission("oa:rfq:invite")
    @RepeatSubmit
    @SysLog("登记供应商邀请")
    public R<OaRfqInvitationService.InviteResult> inviteSuppliers(@PathVariable("id") Long id,
                                                                  @RequestBody @Valid RfqInviteDTO request) {
        return OaBusinessRuleService.attachWarnings(R.ok(rfqs.invite(id, request)));
    }

    @GetMapping("/rfq/email-readiness")
    @SaCheckPermission("oa:rfq:invite")
    public R<MessageChannelReadiness> rfqEmailReadiness() {
        return R.ok(invitations.readiness());
    }

    @PostMapping("/rfq/{id}/notify-award")
    @SaCheckPermission("oa:rfq:invite")
    @RepeatSubmit
    @SysLog("登记询价结果通知邮件")
    public R<Integer> notifyRfqAward(@PathVariable("id") Long id, @RequestBody @Valid VersionRequest request) {
        return R.ok(invitations.notifyAward(id, request.version()));
    }

    @PostMapping("/rfq/invitation-files")
    @SaCheckPermission("oa:rfq:edit")
    @RepeatSubmit
    @SysLog("上传询价邀请私有附件")
    public R<OaPrivateFileStorageService.UploadedFile> uploadInvitationFile(@RequestParam("file") MultipartFile file) {
        return R.ok(privateFiles.upload(OaPrivateFileStorageService.Kind.RFQ_INVITATION, file));
    }

    @GetMapping("/rfq/{id}/invitation-file")
    @SaCheckPermission("oa:rfq:list")
    @SysLog("下载本询价私有附件")
    public ResponseEntity<byte[]> downloadInvitationFile(@PathVariable("id") Long id) {
        return rfqs.attachment(id);
    }

    @PostMapping("/rfq/{id}/decline")
    @SaCheckPermission("oa:rfq:invite")
    @RepeatSubmit
    @SysLog("登记供应商拒绝报价")
    public R<Void> declineRfq(@PathVariable("id") Long id, @RequestBody DeclineRequest request) {
        rfqs.decline(id, request.supplierId(), request.reason());
        return R.ok();
    }

    @PostMapping("/rfq/{id}/items/{itemId}/consumable")
    @SaCheckPermission("oa:rfq:edit")
    @RepeatSubmit
    @SysLog("关联询价采购耗材")
    public R<Void> bindRfqItemConsumable(@PathVariable("id") Long id,
                                         @PathVariable("itemId") Long itemId,
                                         @RequestBody ConsumableRequest request) {
        rfqs.bindConsumable(id, itemId, request.consumableId());
        return R.ok();
    }

    @PostMapping("/rfq/{id}/terminate")
    @SaCheckPermission("oa:rfq:terminate")
    @RepeatSubmit
    @SysLog("取消或流标询价")
    public R<Void> terminateRfq(@PathVariable("id") Long id, @RequestBody EndRequest request) {
        rfqs.terminate(id, request.failed(), request.reason());
        return R.ok();
    }

    @PostMapping("/rfq/{id}/restart")
    @SaCheckPermission("oa:rfq:edit")
    @RepeatSubmit
    @SysLog("重新发起询价")
    public R<Long> restartRfq(@PathVariable("id") Long id, @RequestBody DeadlineRequest request) {
        return R.ok(rfqs.restart(id, request.deadline()));
    }

    @GetMapping("/rfq/{id}/quotations")
    @SaCheckPermission("oa:rfq:quote")
    public R<List<SupplierQuotationVO>> listQuotations(@PathVariable("id") Long id) {
        return R.ok(quotations.list(id).stream().map(SupplierQuotationVO::from).toList());
    }

    @GetMapping("/rfq/quotations/{quotationId}")
    @SaCheckPermission("oa:rfq:quote")
    public R<SupplierQuotationDetailVO> getQuotation(@PathVariable("quotationId") Long quotationId) {
        return R.ok(SupplierQuotationDetailVO.from(quotations.detail(quotationId)));
    }

    @PostMapping("/rfq/quotations")
    @SaCheckPermission("oa:rfq:quote")
    @RepeatSubmit
    @SysLog("录入供应商报价")
    public R<Long> saveQuotation(@RequestBody QuotationSaveRequest request) {
        return R.ok(quotations.save(request.toDTO()));
    }

    @PostMapping("/rfq/quotations/{quotationId}/submit")
    @SaCheckPermission("oa:rfq:quote")
    @RepeatSubmit
    @SysLog("提交供应商报价")
    public R<Void> submitQuotation(@PathVariable("quotationId") Long quotationId) {
        quotations.submit(quotationId);
        return R.ok();
    }

    @PostMapping("/rfq/quotations/{quotationId}/withdraw")
    @SaCheckPermission("oa:rfq:quote")
    @RepeatSubmit
    @SysLog("撤回供应商报价")
    public R<Void> withdrawQuotation(@PathVariable("quotationId") Long quotationId) {
        quotations.withdraw(quotationId);
        return R.ok();
    }

    @PostMapping(value = "/rfq/quotation-files", consumes = "multipart/form-data")
    @SaCheckPermission("oa:rfq:quote")
    @RepeatSubmit
    @SysLog("上传保密供应商报价附件")
    public R<OaQuotationFileService.UploadedFile> uploadQuotationFile(@RequestParam("file") MultipartFile file) {
        return R.ok(files.upload(file));
    }

    @GetMapping("/rfq/quotations/{quotationId}/file")
    @SaCheckPermission("oa:rfq:quote")
    public ResponseEntity<byte[]> downloadQuotationFile(@PathVariable("quotationId") Long quotationId) {
        return quotations.download(quotationId);
    }

    @GetMapping("/rfq/{id}/comparison")
    @SaCheckPermission("oa:rfq:comparison")
    public R<OaRfqComparisonService.Comparison> rfqComparison(@PathVariable("id") Long id) {
        return R.ok(comparisons.comparison(id));
    }

    @GetMapping("/rfq/{id}/comparison/export")
    @SaCheckPermission({"oa:rfq:comparison", "oa:rfq:export"})
    @SysLog("导出保密询价比价")
    public void exportRfqComparison(@PathVariable("id") Long id, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        ExcelUtil.exportExcel(comparisons.export(id), "询价比价表", RfqComparisonExportVo.class, response);
    }

    @PostMapping("/rfq/{id}/award")
    @SaCheckPermission({"oa:rfq:award", "oa:rfq:comparison"})
    @RepeatSubmit
    @SysLog("采购询价定标")
    public R<String> awardRfq(@PathVariable("id") Long id, @RequestBody RfqAwardDTO request) {
        return OaBusinessRuleService.attachWarnings(R.ok(awards.award(id, request)));
    }

    @PostMapping("/rfq/{id}/purchase")
    @SaCheckPermission("oa:rfq:convert")
    @RepeatSubmit
    @SysLog("中标结果生成采购申请")
    public R<PurchaseRequestVO> createPurchaseFromRfq(@PathVariable("id") Long id) {
        return R.ok(awards.createPurchase(id));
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
