package com.cloudflow.oa.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.finance.service.FinAccountingService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 业财一体核算总控接口：会计科目表、借贷凭证、试算平衡、统一应付台账与银行流水认领对账。
 */
@RestController
@RequestMapping("/finance/accounting")
@RequiredArgsConstructor
public class FinAccountingController {

    private final FinAccountingService accountingService;

    @GetMapping("/accounts")
    @SaCheckPermission("oa:payment:list")
    public R<List<FinAccountingService.FinAccountVO>> listAccounts(
            @RequestParam(required = false) String accountType) {
        return R.ok(accountingService.listAccounts(accountType));
    }

    @PostMapping("/accounts")
    @RepeatSubmit
    @SysLog("维护会计科目")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.FinAccountVO> saveAccount(@RequestBody FinAccountingService.FinAccountSaveRequest req) {
        return R.ok(accountingService.saveAccount(req));
    }

    @GetMapping("/vouchers")
    @SaCheckPermission("oa:payment:list")
    public R<List<FinAccountingService.FinVoucherVO>> listVouchers(
            @RequestParam(required = false) String periodMonth,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sourceType) {
        return R.ok(accountingService.listVouchers(periodMonth, status, sourceType));
    }

    @PostMapping("/vouchers")
    @RepeatSubmit
    @SysLog("手工录入记账凭证")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.FinVoucherVO> createVoucher(@RequestBody FinAccountingService.VoucherCreateRequest req) {
        return R.ok(accountingService.createVoucher(req));
    }

    @PostMapping("/vouchers/{id}/post")
    @RepeatSubmit
    @SysLog("凭证过账")
    @SaCheckPermission("oa:payment:edit")
    public R<Void> postVoucher(@PathVariable("id") Long id) {
        accountingService.postVoucher(id);
        return R.ok();
    }

    @PostMapping("/vouchers/{id}/reverse")
    @RepeatSubmit
    @SysLog("凭证红字冲销")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.FinVoucherVO> reverseVoucher(
            @PathVariable("id") Long id,
            @RequestBody(required = false) ReverseReasonRequest req) {
        return R.ok(accountingService.reverseVoucher(id, req == null ? null : req.reason()));
    }

    @GetMapping("/trial-balance")
    @SaCheckPermission("oa:payment:list")
    public R<FinAccountingService.TrialBalanceVO> trialBalance(@RequestParam(required = false) String periodMonth) {
        return R.ok(accountingService.getTrialBalance(periodMonth));
    }

    @GetMapping("/ap")
    @SaCheckPermission("oa:payment:list")
    public R<List<FinAccountingService.FinApVO>> listAp(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String supplierName) {
        return R.ok(accountingService.listApLedgers(status, supplierName));
    }

    @PostMapping("/ap")
    @RepeatSubmit
    @SysLog("登记应付账款")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.FinApVO> createAp(@RequestBody FinAccountingService.ApCreateRequest req) {
        return R.ok(accountingService.createApBill(req));
    }

    @PostMapping("/ap/{id}/settle")
    @RepeatSubmit
    @SysLog("核销应付账款")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.FinApVO> settleAp(
            @PathVariable("id") Long id,
            @RequestBody FinAccountingService.ApSettleRequest req) {
        return R.ok(accountingService.settleApBill(id, req));
    }

    @GetMapping("/ap/aging")
    @SaCheckPermission("oa:payment:list")
    public R<FinAccountingService.ApAgingSummaryVO> apAging() {
        return R.ok(accountingService.getApAgingSummary());
    }

    @GetMapping("/bank-statements")
    @SaCheckPermission("oa:payment:list")
    public R<List<FinAccountingService.FinBankStatementVO>> listBankStatements(
            @RequestParam(required = false) String matchStatus,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return R.ok(accountingService.listBankStatements(matchStatus, direction, startDate, endDate));
    }

    @PostMapping("/bank-statements/import")
    @RepeatSubmit
    @SysLog("批量导入银行流水")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.BankImportResultVO> importBankStatements(
            @RequestBody List<FinAccountingService.BankStatementRowInput> rows) {
        return R.ok(accountingService.importBankStatements(rows));
    }

    @PostMapping("/bank-statements/auto-match")
    @RepeatSubmit
    @SysLog("自动勾稽银行流水")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.BankAutoMatchResultVO> autoMatch() {
        return R.ok(accountingService.autoMatchStatements());
    }

    @PostMapping("/bank-statements/{id}/claim")
    @RepeatSubmit
    @SysLog("人工认领银行流水")
    @SaCheckPermission("oa:payment:edit")
    public R<FinAccountingService.FinBankStatementVO> claimStatement(
            @PathVariable("id") Long id,
            @RequestBody FinAccountingService.BankClaimRequest req) {
        return R.ok(accountingService.claimStatement(id, req));
    }

    public record ReverseReasonRequest(String reason) { }
}
