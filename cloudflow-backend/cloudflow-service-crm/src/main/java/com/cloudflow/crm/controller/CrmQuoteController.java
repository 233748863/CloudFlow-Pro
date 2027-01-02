package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.dto.CrmQuoteFromOpportunityDTO;
import com.cloudflow.crm.domain.dto.CrmQuoteQueryDTO;
import com.cloudflow.crm.domain.dto.CrmQuoteSaveDTO;
import com.cloudflow.crm.domain.vo.CrmQuoteDiffVO;
import com.cloudflow.crm.domain.vo.CrmQuoteVO;
import com.cloudflow.crm.service.ICrmQuoteService;
import com.cloudflow.crm.support.CrmControllerConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/quote")
@SaCheckLogin
@RequiredArgsConstructor
public class CrmQuoteController {

    private final ICrmQuoteService crmQuoteService;

    @GetMapping("/list")
    @SaCheckPermission("crm:quote:list")
    public R<PageResult<CrmQuoteVO>> list(CrmQuoteQueryDTO query, PageQuery pageQuery) {
        return R.ok(crmQuoteService.queryVoPage(CrmControllerConverter.toQuoteQueryEntity(query), pageQuery));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("crm:quote:list")
    public R<CrmQuoteVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(crmQuoteService.getQuoteDetail(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增CRM报价")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("crm:quote:add")
    public R<Void> add(@RequestBody CrmQuoteSaveDTO quote) {
        try {
            return R.result(crmQuoteService.createQuote(
                    CrmControllerConverter.toQuoteEntity(quote),
                    CrmControllerConverter.toQuoteLineEntities(quote)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("从商机生成CRM报价")
    @RepeatSubmit
    @PostMapping("/from-opportunity/{opportunityId}")
    @SaCheckPermission("crm:quote:add")
    public R<CrmQuoteVO> createFromOpportunity(@PathVariable("opportunityId") Long opportunityId,
                                               @RequestParam(value = "priceBookId", required = false) Long priceBookId,
                                               @RequestBody(required = false) CrmQuoteFromOpportunityDTO body) {
        Long effectivePriceBookId = body != null && body.getPriceBookId() != null ? body.getPriceBookId() : priceBookId;
        try {
            return R.ok(crmQuoteService.createQuoteFromOpportunity(opportunityId, effectivePriceBookId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM报价")
    @PutMapping
    @SaCheckPermission("crm:quote:edit")
    public R<Void> edit(@RequestBody CrmQuoteSaveDTO quote) {
        try {
            return R.result(crmQuoteService.updateQuote(
                    CrmControllerConverter.toQuoteEntity(quote),
                    CrmControllerConverter.toQuoteLineEntities(quote)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交CRM报价审批")
    @RepeatSubmit
    @PostMapping({"/submit/{id}", "/{id}/submit-approval"})
    @SaCheckPermission("crm:quote:submit")
    public R<Void> submit(@PathVariable("id") Long id) {
        try {
            return R.result(crmQuoteService.submitQuote(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("发送CRM报价")
    @RepeatSubmit
    @PostMapping("/{id}/send")
    @SaCheckPermission("crm:quote:send")
    public R<Void> send(@PathVariable("id") Long id) {
        try {
            return R.result(crmQuoteService.sendQuote(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("接受CRM报价")
    @RepeatSubmit
    @PostMapping("/{id}/accept")
    @SaCheckPermission("crm:quote:accept")
    public R<Void> accept(@PathVariable("id") Long id) {
        try {
            return R.result(crmQuoteService.acceptQuote(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("CRM报价过期")
    @RepeatSubmit
    @PostMapping("/{id}/expire")
    @SaCheckPermission("crm:quote:expire")
    public R<Void> expire(@PathVariable("id") Long id) {
        try {
            return R.result(crmQuoteService.expireQuote(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("CRM报价生成合同草稿")
    @RepeatSubmit
    @PostMapping("/{id}/contract-draft")
    @SaCheckPermission("crm:contract:draft")
    public R<Long> createContractDraft(@PathVariable("id") Long id) {
        try {
            return R.ok(crmQuoteService.createContractDraft(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("创建CRM报价修订版本")
    @RepeatSubmit
    @PostMapping("/{id}/revise")
    @SaCheckPermission("crm:quote:add")
    public R<CrmQuoteVO> revise(@PathVariable("id") Long id) {
        try {
            return R.ok(crmQuoteService.reviseQuote(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/{id}/diff/{otherId}")
    @SaCheckPermission("crm:quote:list")
    public R<CrmQuoteDiffVO> diff(@PathVariable("id") Long id, @PathVariable("otherId") Long otherId) {
        try {
            return R.ok(crmQuoteService.diffQuotes(id, otherId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/{id}/pdf")
    @SaCheckPermission("crm:quote:list")
    public ResponseEntity<byte[]> exportPdf(@PathVariable("id") Long id) {
        byte[] pdf = crmQuoteService.renderQuotePdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename("quote-" + id + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @SysLog("客户线上签收确认报价")
    @RepeatSubmit
    @PostMapping("/{id}/customer-sign")
    @SaCheckPermission("crm:quote:accept")
    public R<CrmQuoteVO> customerSign(@PathVariable("id") Long id, @RequestBody QuoteSignRequest body) {
        try {
            return R.ok(crmQuoteService.signOffQuote(
                    id,
                    body == null ? null : body.signerName(),
                    body == null ? null : body.remark()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    public record QuoteSignRequest(String signerName, String remark) { }

    @SysLog("删除CRM报价")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("crm:quote:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        List<CrmQuote> updates = new ArrayList<>();
        for (Long id : ids) {
            CrmQuote existing;
            try {
                existing = crmQuoteService.getAccessibleQuote(id);
            } catch (IllegalArgumentException e) {
                return R.fail(e.getMessage());
            }
            if (existing.getContractId() != null) {
                return R.fail("报价 " + existing.getQuoteNo() + " 已关联 OA 合同，不允许删除");
            }
            String status = existing.getStatus();
            if (!CrmConstants.QuoteStatus.DRAFT.equals(status)
                    && !CrmConstants.QuoteStatus.REJECTED.equals(status)
                    && !CrmConstants.QuoteStatus.EXPIRED.equals(status)) {
                return R.fail("仅草稿、已驳回或已过期状态的报价允许删除，当前状态：" + status);
            }
            CrmQuote quote = new CrmQuote();
            quote.setQuoteId(id);
            quote.setDeleted(1);
            updates.add(quote);
        }
        crmQuoteService.updateBatchById(updates);
        return R.ok();
    }
}
