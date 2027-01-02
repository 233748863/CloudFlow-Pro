package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.job.model.JobResult;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrPayrollBasisRequest;
import com.cloudflow.hr.domain.dto.HrPayrollBatchCreateRequest;
import com.cloudflow.hr.domain.dto.HrPayrollCorrectionRequest;
import com.cloudflow.hr.domain.dto.compensation.HrPayrollPeriodPayload;
import com.cloudflow.hr.domain.dto.compensation.HrTaxSlabDetailPayload;
import com.cloudflow.hr.domain.dto.compensation.HrTaxSlabPayload;
import com.cloudflow.hr.domain.vo.compensation.HrCompStructureVO;
import com.cloudflow.hr.domain.vo.compensation.HrPaidSalaryOptionVO;
import com.cloudflow.hr.domain.vo.compensation.HrPayrollBatchDetailVO;
import com.cloudflow.hr.domain.vo.compensation.HrPayrollBatchEmployeeVO;
import com.cloudflow.hr.domain.vo.compensation.HrPayrollBatchVO;
import com.cloudflow.hr.domain.vo.compensation.HrPayrollCorrectionVO;
import com.cloudflow.hr.domain.vo.compensation.HrPayrollPeriodVO;
import com.cloudflow.hr.domain.vo.compensation.HrSalarySlipVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxSlabDetailVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxSlabVO;
import com.cloudflow.hr.service.HrPayrollBatchService;
import com.cloudflow.hr.service.HrPayrollConfigurationService;
import com.cloudflow.hr.service.HrPayrollCorrectionService;
import com.cloudflow.hr.service.HrPayrollExportService;
import com.cloudflow.hr.service.HrPayrollTaxCalculator;
import com.cloudflow.hr.service.HrRuleAsyncExecutor;
import com.cloudflow.hr.service.HrRuleProofService;
import com.cloudflow.hr.service.HrSalarySlipPrintService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HR 薪资周期、税率表、算薪批次、工资单与工资补正控制器。
 */
@RestController
@RequestMapping("/compensation/payroll")
@RequiredArgsConstructor
public class HrPayrollBatchController {

    private final HrPayrollBatchService batches;
    private final HrPayrollConfigurationService configuration;
    private final HrPayrollCorrectionService corrections;
    private final HrRuleAsyncExecutor executor;
    private final HrSalarySlipPrintService printService;
    private final HrRuleProofService proofService;
    private final HrPayrollExportService exportService;

    @GetMapping("/deductions/{id}/proof")
    @SaCheckPermission("hr:payroll:verify")
    public ResponseEntity<byte[]> proof(@PathVariable Long id) {
        return proofService.download(configuration.deduction(id).getProofFileUrl(), "HR_TAX_PROOF");
    }

    @GetMapping("/config/periods")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrPayrollPeriodVO>> listPeriods(@RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String frequency) {
        return R.ok(configuration.listPeriods(status, frequency));
    }

    @GetMapping("/config/tax-slabs")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrTaxSlabVO>> listTaxSlabs(@RequestParam(required = false) String status,
                                             @RequestParam(required = false) String region) {
        return R.ok(configuration.listTaxSlabs(status, region));
    }

    @GetMapping("/config/tax-slab-details")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrTaxSlabDetailVO>> listTaxSlabDetails(@RequestParam(required = false) Long slabId) {
        return R.ok(configuration.listTaxSlabDetails(slabId));
    }

    @GetMapping("/config/structures")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrCompStructureVO>> listStructures(@RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) Integer status) {
        return R.ok(configuration.listStructures(keyword, status));
    }

    @SysLog("核定薪资结构计薪口径")
    @RepeatSubmit
    @PutMapping("/structures/{id}")
    @SaCheckPermission("hr:payroll:configure")
    public R<Void> saveBasis(@PathVariable Long id, @RequestBody HrPayrollBasisRequest payload) {
        configuration.saveBasis(id, payload);
        return R.ok();
    }

    @SysLog("创建薪资周期")
    @RepeatSubmit
    @PostMapping("/periods")
    @SaCheckPermission("hr:payroll:configure")
    public R<Long> createPeriod(@RequestBody HrPayrollPeriodPayload payload) {
        return R.ok(configuration.savePeriod(null, payload));
    }

    @SysLog("修改薪资周期")
    @RepeatSubmit
    @PutMapping("/periods/{id}")
    @SaCheckPermission("hr:payroll:configure")
    public R<Long> updatePeriod(@PathVariable Long id, @RequestBody HrPayrollPeriodPayload payload) {
        return R.ok(configuration.savePeriod(id, payload));
    }

    @SysLog("关闭薪资周期")
    @RepeatSubmit
    @PostMapping("/periods/{id}/close")
    @SaCheckPermission("hr:payroll:configure")
    public R<Void> closePeriod(@PathVariable Long id) {
        configuration.closePeriod(id);
        return R.ok();
    }

    @SysLog("创建个税税率表")
    @RepeatSubmit
    @PostMapping("/tax-slabs")
    @SaCheckPermission("hr:payroll:configure")
    public R<Long> createSlab(@RequestBody HrTaxSlabPayload payload) {
        return R.ok(configuration.saveSlab(null, payload));
    }

    @SysLog("修改个税税率表")
    @RepeatSubmit
    @PutMapping("/tax-slabs/{id}")
    @SaCheckPermission("hr:payroll:configure")
    public R<Long> updateSlab(@PathVariable Long id, @RequestBody HrTaxSlabPayload payload) {
        return R.ok(configuration.saveSlab(id, payload));
    }

    @SysLog("配置个税档位")
    @RepeatSubmit
    @PutMapping("/tax-slabs/{id}/details")
    @SaCheckPermission("hr:payroll:configure")
    public R<Void> saveDetails(@PathVariable Long id, @RequestBody List<HrTaxSlabDetailPayload> payload) {
        configuration.saveDetails(id, payload);
        return R.ok();
    }

    @GetMapping("/batches")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrPayrollBatchVO>> list() {
        return R.ok(batches.listVOs());
    }

    @GetMapping("/batches/{id}")
    @SaCheckPermission("hr:payroll:list")
    public R<HrPayrollBatchDetailVO> detail(@PathVariable Long id) {
        return R.ok(batches.detailVO(id));
    }

    @SysLog("预览算薪员工与前置校验")
    @RepeatSubmit
    @PostMapping("/batches/preview")
    @SaCheckPermission("hr:payroll:create")
    public R<List<HrPayrollBatchEmployeeVO>> preview(@RequestBody HrPayrollBatchCreateRequest payload) {
        return R.ok(batches.previewVOs(payload));
    }

    @SysLog("创建薪资批次")
    @RepeatSubmit
    @PostMapping("/batches")
    @SaCheckPermission("hr:payroll:create")
    public R<Long> create(@RequestBody HrPayrollBatchCreateRequest payload) {
        return R.ok(batches.create(payload));
    }

    @SysLog("调整批次员工清单")
    @RepeatSubmit
    @PutMapping("/batches/{id}/employees")
    @SaCheckPermission("hr:payroll:create")
    public R<Void> employees(@PathVariable Long id, @RequestBody HrPayrollBatchCreateRequest payload) {
        batches.replaceEmployees(id, payload);
        return R.ok();
    }

    @SysLog("计算薪资批次")
    @RepeatSubmit
    @PostMapping("/batches/{id}/calculate")
    @SaCheckPermission("hr:payroll:calculate")
    public R<String> calculate(@PathVariable Long id) {
        return R.ok(batches.start(id, false));
    }

    @SysLog("重跑算薪失败员工")
    @RepeatSubmit
    @PostMapping("/batches/{id}/retry")
    @SaCheckPermission("hr:payroll:calculate")
    public R<String> retry(@PathVariable Long id) {
        return R.ok(batches.start(id, true));
    }

    @SysLog("提交薪资批次")
    @RepeatSubmit
    @PostMapping("/batches/{id}/submit")
    @SaCheckPermission("hr:payroll:submit")
    public R<Void> submit(@PathVariable Long id) {
        batches.submit(id);
        return R.ok();
    }

    @SysLog("发起薪资批次审批流")
    @RepeatSubmit
    @PostMapping("/batches/{id}/submit-approval")
    @SaCheckPermission("hr:payroll:submit")
    public R<String> submitApproval(@PathVariable Long id) {
        return R.ok(batches.submitForApproval(id));
    }

    @SysLog("导出银行代发报盘CSV")
    @GetMapping("/batches/{id}/bank-export")
    @SaCheckPermission("hr:payroll:pay")
    public ResponseEntity<byte[]> exportBankTransfer(@PathVariable Long id) {
        byte[] content = exportService.exportBankTransferCsv(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("payroll-bank-" + id + ".csv").build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @SysLog("导出自然人个税申报表CSV")
    @GetMapping("/batches/{id}/tax-export")
    @SaCheckPermission("hr:payroll:list")
    public ResponseEntity<byte[]> exportTaxDeclaration(@PathVariable Long id) {
        byte[] content = exportService.exportTaxDeclarationCsv(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("payroll-tax-" + id + ".csv").build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @PostMapping("/annual-bonus/simulate")
    @SaCheckPermission("hr:payroll:list")
    public R<HrPayrollTaxCalculator.AnnualBonusTaxResult> simulateAnnualBonus(@RequestBody AnnualBonusRequest request) {
        java.math.BigDecimal bonus = request == null ? java.math.BigDecimal.ZERO : request.bonusAmount();
        return R.ok(HrPayrollTaxCalculator.calculateAnnualBonusTax(bonus));
    }

    public record AnnualBonusRequest(java.math.BigDecimal bonusAmount) { }

    @SysLog("登记批次工资发放")
    @RepeatSubmit
    @PostMapping("/batches/{id}/pay")
    @SaCheckPermission("hr:payroll:pay")
    public R<Void> pay(@PathVariable Long id) {
        batches.pay(id);
        return R.ok();
    }

    @SysLog("取消薪资批次")
    @RepeatSubmit
    @PostMapping("/batches/{id}/cancel")
    @SaCheckPermission("hr:payroll:cancel")
    public R<Void> cancel(@PathVariable Long id) {
        batches.cancel(id);
        return R.ok();
    }

    @GetMapping("/tasks/{executeNo}")
    @SaCheckPermission("hr:payroll:calculate")
    public R<JobResult> task(@PathVariable String executeNo) {
        return R.ok(executor.status(executeNo));
    }

    @GetMapping("/slips/preview")
    @SaCheckPermission("hr:payroll:list")
    public R<HrSalarySlipVO> previewSalary(@RequestParam Long employeeId,
                                           @RequestParam Long periodId,
                                           @RequestParam(defaultValue = "false") boolean deductUnverified) {
        return R.ok(batches.previewSalaryVO(employeeId, periodId, deductUnverified));
    }

    @GetMapping("/slips/paid-options")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrPaidSalaryOptionVO>> paidSalaryOptions(@RequestParam Long employeeId,
                                                           @RequestParam Long periodId) {
        return R.ok(batches.paidSalaryOptionVOs(employeeId, periodId));
    }

    @GetMapping("/slips/{id}")
    @SaCheckPermission("hr:payroll:list")
    public R<HrSalarySlipVO> slip(@PathVariable Long id) {
        return R.ok(batches.salarySlipVO(id));
    }

    @GetMapping("/slips/{id}/pdf")
    @SaCheckPermission("hr:payroll:list")
    public ResponseEntity<byte[]> print(@PathVariable Long id) {
        return printService.response(batches.salarySlip(id));
    }

    @GetMapping("/corrections")
    @SaCheckPermission("hr:payroll:list")
    public R<List<HrPayrollCorrectionVO>> corrections() {
        return R.ok(corrections.listVOs());
    }

    @SysLog(value = "发起工资补正审批", logParams = false)
    @RepeatSubmit
    @PostMapping("/corrections")
    @SaCheckPermission("hr:payroll:correct")
    public R<Long> correct(@RequestBody HrPayrollCorrectionRequest payload) {
        return R.ok(corrections.create(payload));
    }

    @SysLog("登记补正工资发放")
    @RepeatSubmit
    @PostMapping("/corrections/{id}/pay")
    @SaCheckPermission("hr:payroll:pay")
    public R<Void> payCorrection(@PathVariable Long id) {
        corrections.pay(id);
        return R.ok();
    }
}
