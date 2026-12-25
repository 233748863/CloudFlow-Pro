package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrBenefitSchemePayload;
import com.cloudflow.hr.domain.dto.HrCompChangePayload;
import com.cloudflow.hr.domain.dto.HrCompComponentPayload;
import com.cloudflow.hr.domain.dto.HrCompGradePayload;
import com.cloudflow.hr.domain.dto.HrCompStructurePayload;
import com.cloudflow.hr.domain.dto.HrCompensationSimulateRequest;
import com.cloudflow.hr.domain.dto.HrEmployeeBenefitPayload;
import com.cloudflow.hr.domain.dto.HrEmployeeCompPayload;
import com.cloudflow.hr.domain.dto.HrTaxDeductionPayload;
import com.cloudflow.hr.domain.dto.HrTaxProfilePayload;
import com.cloudflow.hr.domain.dto.compensation.HrCompCommonQueryDTO;
import com.cloudflow.hr.domain.vo.compensation.HrBenefitSchemeVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompChangeVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompComponentVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompGradeVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompStructureVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompensationSimulateVO;
import com.cloudflow.hr.domain.vo.compensation.HrEmployeeBenefitVO;
import com.cloudflow.hr.domain.vo.compensation.HrEmployeeCompVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxDeductionVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxProfileVO;
import com.cloudflow.hr.service.HrCompensationConfigService;
import com.cloudflow.hr.service.HrPayrollConfigurationService;
import com.cloudflow.hr.service.IHrCompensationSimulationService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HR 薪酬体系、社保福利、个税档案与薪酬试算控制器。
 */
@RestController
@RequestMapping("/compensation")
@RequiredArgsConstructor
public class HrCompensationConfigController {

    private final HrCompensationConfigService compConfigService;
    private final HrPayrollConfigurationService payrollConfigurationService;
    private final IHrCompensationSimulationService compensationSimulationService;

    // ==================== 薪酬试算 ====================

    @SysLog("HR薪酬模拟")
    @RepeatSubmit
    @PostMapping("/simulate")
    @SaCheckPermission("hr:compensation:list")
    public R<HrCompensationSimulateVO> simulate(@RequestBody HrCompensationSimulateRequest request) {
        return R.ok(compensationSimulationService.simulate(request));
    }

    // ==================== 薪酬项 ====================

    @GetMapping("/components")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrCompComponentVO>> listComponents(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listComponents(query));
    }

    @SysLog("新增HR薪酬项")
    @RepeatSubmit
    @PostMapping("/components")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createComponent(@RequestBody HrCompComponentPayload payload) {
        return R.ok(compConfigService.createComponent(payload));
    }

    @SysLog("修改HR薪酬项")
    @PutMapping("/components/{id}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> updateComponent(@PathVariable Long id, @RequestBody HrCompComponentPayload payload) {
        compConfigService.updateComponent(id, payload);
        return R.ok();
    }

    @SysLog("删除HR薪酬项")
    @DeleteMapping("/components/{id}")
    @SaCheckPermission("hr:compensation:remove")
    public R<Void> deleteComponent(@PathVariable Long id) {
        compConfigService.deleteComponent(id);
        return R.ok();
    }

    // ==================== 薪酬结构 ====================

    @GetMapping("/structures")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrCompStructureVO>> listStructures(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listStructures(query));
    }

    @SysLog("新增HR薪酬结构")
    @RepeatSubmit
    @PostMapping("/structures")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createStructure(@RequestBody HrCompStructurePayload payload) {
        return R.ok(compConfigService.createStructure(payload));
    }

    @SysLog("修改HR薪酬结构")
    @PutMapping("/structures/{id}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> updateStructure(@PathVariable Long id, @RequestBody HrCompStructurePayload payload) {
        compConfigService.updateStructure(id, payload);
        return R.ok();
    }

    @SysLog("删除HR薪酬结构")
    @DeleteMapping("/structures/{id}")
    @SaCheckPermission("hr:compensation:remove")
    public R<Void> deleteStructure(@PathVariable Long id) {
        compConfigService.deleteStructure(id);
        return R.ok();
    }

    // ==================== 薪级带宽 ====================

    @GetMapping("/grades")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrCompGradeVO>> listGrades(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listGrades(query));
    }

    @SysLog("新增HR薪级")
    @RepeatSubmit
    @PostMapping("/grades")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createGrade(@RequestBody HrCompGradePayload payload) {
        return R.ok(compConfigService.createGrade(payload));
    }

    @SysLog("删除HR薪级")
    @DeleteMapping("/grades/{id}")
    @SaCheckPermission("hr:compensation:remove")
    public R<Void> deleteGrade(@PathVariable Long id) {
        compConfigService.deleteGrade(id);
        return R.ok();
    }

    // ==================== 员工定薪 ====================

    @GetMapping("/employee-compensations")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrEmployeeCompVO>> listEmployeeComps(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listEmployeeComps(query));
    }

    @SysLog("新增HR员工薪酬")
    @RepeatSubmit
    @PostMapping("/employee-compensations")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createEmployeeComp(@RequestBody HrEmployeeCompPayload payload) {
        return R.ok(compConfigService.createEmployeeComp(payload));
    }

    @SysLog("修改HR员工薪酬")
    @PutMapping("/employee-compensations/{id}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> updateEmployeeComp(@PathVariable Long id, @RequestBody HrEmployeeCompPayload payload) {
        compConfigService.updateEmployeeComp(id, payload);
        return R.ok();
    }

    // ==================== 调薪变更 ====================

    @GetMapping("/changes")
    @SaCheckPermission("hr:compensation:list")
    public R<PageResult<HrCompChangeVO>> listCompChanges(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.pageCompChanges(query));
    }

    @SysLog("新增HR调薪变更")
    @RepeatSubmit
    @PostMapping("/changes")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createCompChange(@RequestBody HrCompChangePayload payload) {
        return R.ok(compConfigService.createCompChange(payload));
    }

    @SysLog("变更HR调薪状态")
    @RepeatSubmit
    @PostMapping("/changes/{id}/{action}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> changeCompChangeStatus(@PathVariable Long id, @PathVariable String action) {
        compConfigService.changeCompChangeStatus(id, action);
        return R.ok();
    }

    // ==================== 社保福利方案与员工福利 ====================

    @GetMapping("/benefits")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrBenefitSchemeVO>> listBenefits(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listBenefitSchemes(query));
    }

    @SysLog("新增HR福利方案")
    @RepeatSubmit
    @PostMapping("/benefits")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createBenefit(@RequestBody HrBenefitSchemePayload payload) {
        return R.ok(compConfigService.createBenefitScheme(payload));
    }

    @SysLog("修改HR福利方案")
    @PutMapping("/benefits/{id}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> updateBenefit(@PathVariable Long id, @RequestBody HrBenefitSchemePayload payload) {
        compConfigService.updateBenefitScheme(id, payload);
        return R.ok();
    }

    @GetMapping("/employee-benefits")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrEmployeeBenefitVO>> listEmployeeBenefits(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listEmployeeBenefits(query));
    }

    @SysLog("新增HR员工福利")
    @RepeatSubmit
    @PostMapping("/employee-benefits")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createEmployeeBenefit(@RequestBody HrEmployeeBenefitPayload payload) {
        return R.ok(compConfigService.createEmployeeBenefit(payload));
    }

    // ==================== 个税档案与专项附加扣除 ====================

    @GetMapping("/tax-profiles")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrTaxProfileVO>> listTaxProfiles(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listTaxProfiles(query));
    }

    @SysLog("新增HR个税档案")
    @RepeatSubmit
    @PostMapping("/tax-profiles")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createTaxProfile(@RequestBody HrTaxProfilePayload payload) {
        return R.ok(payrollConfigurationService.saveProfile(null, payload));
    }

    @SysLog("修改HR个税档案")
    @RepeatSubmit
    @PutMapping("/tax-profiles/{id}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> updateTaxProfile(@PathVariable Long id, @RequestBody HrTaxProfilePayload payload) {
        payrollConfigurationService.saveProfile(id, payload);
        return R.ok();
    }

    @GetMapping("/tax-deductions")
    @SaCheckPermission("hr:compensation:list")
    public R<List<HrTaxDeductionVO>> listTaxDeductions(@Validated @ModelAttribute HrCompCommonQueryDTO query) {
        return R.ok(compConfigService.listTaxDeductions(query));
    }

    @SysLog("新增HR个税扣除")
    @RepeatSubmit
    @PostMapping("/tax-deductions")
    @SaCheckPermission("hr:compensation:add")
    public R<Long> createTaxDeduction(@RequestBody HrTaxDeductionPayload payload) {
        return R.ok(payrollConfigurationService.saveDeduction(null, payload));
    }

    @SysLog("修改HR个税扣除")
    @RepeatSubmit
    @PutMapping("/tax-deductions/{id}")
    @SaCheckPermission("hr:compensation:edit")
    public R<Void> updateTaxDeduction(@PathVariable Long id, @RequestBody HrTaxDeductionPayload payload) {
        payrollConfigurationService.saveDeduction(id, payload);
        return R.ok();
    }

    @SysLog("删除HR个税扣除")
    @RepeatSubmit
    @DeleteMapping("/tax-deductions/{id}")
    @SaCheckPermission("hr:compensation:remove")
    public R<Void> deleteTaxDeduction(@PathVariable Long id) {
        payrollConfigurationService.deleteDeduction(id);
        return R.ok();
    }

    @SysLog("审核专项扣除证明")
    @RepeatSubmit
    @PostMapping("/tax-deductions/{id}/verify")
    @SaCheckPermission("hr:payroll:verify")
    public R<Void> verifyTaxDeduction(@PathVariable Long id,
                                      @RequestParam boolean approved,
                                      @RequestParam(required = false) String reason) {
        payrollConfigurationService.verifyDeduction(id, approved, reason);
        return R.ok();
    }
}
