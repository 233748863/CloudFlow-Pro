package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalFinanceAttachment;
import com.cloudflow.common.core.domain.PortalFinancePublicationVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.OaInvoiceWriteoff;
import com.cloudflow.oa.domain.dto.FinancePublicationConfirmRequest;
import com.cloudflow.oa.domain.dto.InvoiceRequest;
import com.cloudflow.oa.domain.dto.InvoiceVerifyRequest;
import com.cloudflow.oa.domain.dto.InvoiceVoidRequest;
import com.cloudflow.oa.domain.dto.InvoiceWriteoffRequest;
import com.cloudflow.oa.domain.vo.InvoiceVO;
import com.cloudflow.oa.domain.vo.InvoiceWriteoffVO;
import com.cloudflow.oa.service.IOaInvoiceService;
import com.cloudflow.oa.service.impl.OaFinancePublicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 发票与财务门户公开统一 Controller
 */
@RestController
@RequestMapping("/invoice")
@RequiredArgsConstructor
public class InvoiceController {

    private final IOaInvoiceService oaInvoiceService;
    private final OaFinancePublicationService publication;

    @GetMapping("/list")
    @SaCheckPermission("oa:invoice:list")
    public R<PageResult<InvoiceVO>> list(InvoiceRequest query, PageQuery pageQuery) {
        OaInvoice filter = query == null ? new OaInvoice() : query.toEntity();
        String keyword = query == null ? null : query.getKeyword();
        return R.ok(oaInvoiceService.queryPage(filter, keyword, pageQuery));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:invoice:list")
    public R<InvoiceVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(oaInvoiceService.getInvoiceInfo(id));
        } catch (IllegalArgumentException failure) {
            return R.fail(failure.getMessage());
        }
    }

    @GetMapping("/{id}/writeoff/list")
    @SaCheckPermission("oa:invoice:list")
    public R<List<InvoiceWriteoffVO>> writeoffList(@PathVariable("id") Long id) {
        try {
            List<InvoiceWriteoffVO> items = oaInvoiceService.listWriteoffHistory(id)
                    .stream()
                    .map(InvoiceWriteoffVO::from)
                    .toList();
            return R.ok(items);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增发票")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:invoice:add")
    public R<Void> add(@RequestBody InvoiceRequest request) {
        try {
            return R.result(oaInvoiceService.createInvoice(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改发票")
    @PutMapping
    @SaCheckPermission("oa:invoice:edit")
    public R<Void> edit(@RequestBody InvoiceRequest request) {
        try {
            return R.result(oaInvoiceService.updateInvoice(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("绑定发票业务单据")
    @PutMapping("/bind/{id}")
    @SaCheckPermission("oa:invoice:bind")
    public R<Void> bind(@PathVariable("id") Long id, @RequestBody InvoiceRequest request) {
        try {
            return R.result(oaInvoiceService.bindInvoice(id, request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("核销发票")
    @RepeatSubmit
    @PostMapping({"/{id}/writeoff", "/{id}/write-off"})
    @SaCheckPermission("oa:invoice:writeoff")
    public R<Void> writeoff(@PathVariable("id") Long id, @RequestBody InvoiceWriteoffRequest request) {
        try {
            OaInvoiceWriteoff writeoff = request.toEntity();
            writeoff.setInvoiceId(id);
            return R.result(oaInvoiceService.writeoffInvoice(writeoff, request.getInvoiceVersion()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("作废发票")
    @RepeatSubmit
    @PostMapping("/{id}/void")
    @SaCheckPermission("oa:invoice:void")
    public R<Void> voidInvoice(@PathVariable("id") Long id,
                               @RequestBody(required = false) InvoiceVoidRequest request) {
        try {
            String remark = request == null ? null : request.resolveRemark();
            return R.result(oaInvoiceService.voidInvoice(id, remark));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("发票验真")
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    @SaCheckPermission("oa:invoice:edit")
    public R<InvoiceVO> verifyInvoice(@PathVariable("id") Long id,
                                      @RequestBody(required = false) InvoiceVerifyRequest request) {
        try {
            String verifyCode = request == null ? null : request.getVerifyCode();
            return R.ok(oaInvoiceService.verifyInvoice(id, verifyCode));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除发票")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:invoice:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaInvoiceService.removeInvoices(ids));
        } catch (IllegalArgumentException failure) {
            return R.fail(failure.getMessage());
        }
    }

    // ==================== 财务门户公开 (/invoice/{id}/portal-publication) ====================

    @GetMapping("/{id}/portal-publication")
    @SaCheckPermission("crm:portal-finance:manage")
    public R<PortalFinancePublicationVO> previewPublication(@PathVariable("id") Long id) {
        return R.ok(publication.preview(id));
    }

    @PutMapping("/{id}/portal-publication")
    @SysLog("核对财务公开状态")
    @SaCheckPermission("crm:portal-finance:manage")
    public R<PortalFinancePublicationVO> confirmPublication(
            @PathVariable("id") Long id,
            @RequestBody FinancePublicationConfirmRequest request) {
        return R.ok(publication.confirm(id, request));
    }

    @PostMapping(value = "/{id}/portal-publication/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RepeatSubmit
    @SysLog("上传财务公开票据")
    @SaCheckPermission("crm:portal-finance:manage")
    public R<PortalFinanceAttachment> uploadPublicationFile(
            @PathVariable("id") Long id,
            @RequestPart("file") MultipartFile file) {
        return R.ok(publication.upload(id, file));
    }
}
