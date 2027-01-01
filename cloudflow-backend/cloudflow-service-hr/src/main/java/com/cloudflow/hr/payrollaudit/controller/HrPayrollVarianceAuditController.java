package com.cloudflow.hr.payrollaudit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.payrollaudit.dto.PayrollVarianceBatchConfirmDTO;
import com.cloudflow.hr.payrollaudit.dto.PayrollVarianceConfirmDTO;
import com.cloudflow.hr.payrollaudit.dto.PayrollVarianceRegenerateDTO;
import com.cloudflow.hr.payrollaudit.service.HrPayrollVarianceAuditService;
import com.cloudflow.hr.payrollaudit.vo.PayrollVarianceAuditVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * V2-HR-05 发薪前环比异常波动自动审计与逐项归因穿透控制器。
 */
@RestController
@RequestMapping("/compensation/payroll/batches/{batchId}/variance-audit")
@RequiredArgsConstructor
@Tag(name = "HR发薪前环比差异审计", description = "算薪发薪前环比异常波动自动审计、归因穿透与核验门禁")
public class HrPayrollVarianceAuditController {

    private final HrPayrollVarianceAuditService varianceAuditService;

    @GetMapping
    @SaCheckPermission("hr:payroll-audit:view")
    @Operation(summary = "查询算薪批次环比差异审计报告")
    public R<PayrollVarianceAuditVO> getAudit(
            @PathVariable Long batchId,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Boolean unconfirmedOnly) {
        return R.ok(varianceAuditService.getAudit(batchId, severity, unconfirmedOnly));
    }

    @SysLog("重算发薪前环比差异审计")
    @RepeatSubmit
    @PostMapping("/regenerate")
    @SaCheckPermission("hr:payroll-audit:confirm")
    @Operation(summary = "重新生成环比差异审计报告（支持自定义阈值）")
    public R<PayrollVarianceAuditVO> regenerate(
            @PathVariable Long batchId,
            @Valid @RequestBody(required = false) PayrollVarianceRegenerateDTO dto) {
        BigDecimal warnPct = dto != null ? dto.getWarnPctThreshold() : null;
        BigDecimal warnAbs = dto != null ? dto.getWarnAbsThreshold() : null;
        return R.ok(varianceAuditService.generateOrRefresh(batchId, warnPct, warnAbs));
    }

    @SysLog("核实确认发薪差异预警项")
    @RepeatSubmit
    @PostMapping("/items/{itemId}/confirm")
    @SaCheckPermission("hr:payroll-audit:confirm")
    @Operation(summary = "单条高波动预警项人工核实签注确认")
    public R<PayrollVarianceAuditVO> confirmItem(
            @PathVariable Long batchId,
            @PathVariable Long itemId,
            @Valid @RequestBody PayrollVarianceConfirmDTO dto) {
        return R.ok(varianceAuditService.confirmItem(batchId, itemId, dto.getRemark()));
    }

    @SysLog("批量核实确认发薪差异预警项")
    @RepeatSubmit
    @PostMapping("/items/batch-confirm")
    @SaCheckPermission("hr:payroll-audit:confirm")
    @Operation(summary = "批量核实签注确认高波动预警项")
    public R<PayrollVarianceAuditVO> batchConfirm(
            @PathVariable Long batchId,
            @Valid @RequestBody PayrollVarianceBatchConfirmDTO dto) {
        return R.ok(varianceAuditService.batchConfirm(batchId, dto.getItemIds(), dto.getRemark()));
    }
}
