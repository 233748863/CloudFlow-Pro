package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrEmergencyContactPayload;
import com.cloudflow.hr.domain.dto.HrEmployeeContractPayload;
import com.cloudflow.hr.domain.dto.HrEmployeeDocumentPayload;
import com.cloudflow.hr.domain.dto.HrEmployeePayload;
import com.cloudflow.hr.domain.dto.employee.HrEmployeeCommonQueryDTO;
import com.cloudflow.hr.domain.vo.employee.HrComplianceAlertVO;
import com.cloudflow.hr.domain.vo.employee.HrEmergencyContactVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeContractVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeDocumentVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeOnboardingResultVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeProfileDrawerVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeProfileSensitiveVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeVO;
import com.cloudflow.hr.service.HrComplianceAlertService;
import com.cloudflow.hr.service.HrEmployeeOnboardingService;
import com.cloudflow.hr.service.HrEmployeeService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HR 员工档案统一控制器（移除裸 POST /employees 绕审批建档口子，所有入职统一走 /employees/onboarding-requests）。
 */
@RestController
@RequestMapping("/employees")
@RequiredArgsConstructor
public class HrEmployeeController {

    private final HrEmployeeService employeeService;
    private final HrEmployeeOnboardingService onboardingService;
    private final HrComplianceAlertService complianceAlertService;

    @GetMapping("/compliance-alerts")
    @SaCheckPermission("hr:employees:list")
    public R<List<HrComplianceAlertVO>> complianceAlerts() {
        return R.ok(complianceAlertService.listCurrentTenantAlerts());
    }

    @GetMapping("/current")
    @SaCheckPermission("hr:employees:view")
    public R<HrEmployeeVO> currentEmployee() {
        return R.ok(employeeService.getCurrentEmployee());
    }

    @GetMapping
    @SaCheckPermission("hr:employees:list")
    public R<PageResult<HrEmployeeVO>> listEmployees(@Validated @ModelAttribute HrEmployeeCommonQueryDTO query) {
        return R.ok(employeeService.pageEmployees(query));
    }

    @SysLog("发起HR员工入职审批")
    @RepeatSubmit
    @PostMapping("/onboarding-requests")
    @SaCheckPermission("hr:employees:add")
    public R<HrEmployeeOnboardingResultVO> createEmployeeOnboardingRequest(@RequestBody HrEmployeePayload payload) {
        return R.ok(onboardingService.submit(payload));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("hr:employees:view")
    public R<HrEmployeeVO> getEmployee(@PathVariable Long id) {
        return R.ok(employeeService.getEmployee(id));
    }

    @GetMapping("/{id}/profile-drawer")
    @SaCheckPermission("hr:employees:view")
    public R<HrEmployeeProfileDrawerVO> getEmployeeProfileDrawer(@PathVariable Long id) {
        return R.ok(employeeService.getProfileDrawer(id));
    }

    @GetMapping("/{id}/sensitive")
    @SaCheckPermission("hr:employees:view")
    public R<HrEmployeeProfileSensitiveVO> getEmployeeSensitive(@PathVariable Long id) {
        return R.ok(employeeService.getEmployeeSensitive(id));
    }

    @SysLog("修改HR员工")
    @PutMapping("/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> updateEmployee(@PathVariable Long id, @RequestBody HrEmployeePayload payload) {
        employeeService.updateEmployee(id, payload);
        return R.ok();
    }

    @SysLog("删除HR员工")
    @DeleteMapping("/{id}")
    @SaCheckPermission("hr:employees:remove")
    public R<Void> deleteEmployee(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
        return R.ok();
    }

    @GetMapping("/{employeeId}/contracts")
    @SaCheckPermission("hr:employees:view")
    public R<List<HrEmployeeContractVO>> listContracts(@PathVariable Long employeeId) {
        return R.ok(employeeService.listContracts(employeeId));
    }

    @SysLog("新增HR员工合同")
    @RepeatSubmit
    @PostMapping("/contracts")
    @SaCheckPermission("hr:employees:edit")
    public R<Long> createContract(@RequestBody HrEmployeeContractPayload payload) {
        return R.ok(employeeService.createContract(payload));
    }

    @SysLog("修改HR员工合同")
    @PutMapping("/contracts/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> updateContract(@PathVariable Long id, @RequestBody HrEmployeeContractPayload payload) {
        employeeService.updateContract(id, payload);
        return R.ok();
    }

    @SysLog("删除HR员工合同")
    @DeleteMapping("/contracts/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> deleteContract(@PathVariable Long id) {
        employeeService.deleteContract(id);
        return R.ok();
    }

    @GetMapping("/{employeeId}/documents")
    @SaCheckPermission("hr:employees:view")
    public R<List<HrEmployeeDocumentVO>> listDocuments(@PathVariable Long employeeId) {
        return R.ok(employeeService.listDocuments(employeeId));
    }

    @SysLog("新增HR员工证件")
    @RepeatSubmit
    @PostMapping("/documents")
    @SaCheckPermission("hr:employees:edit")
    public R<Long> createDocument(@RequestBody HrEmployeeDocumentPayload payload) {
        return R.ok(employeeService.createDocument(payload));
    }

    @SysLog("修改HR员工证件")
    @PutMapping("/documents/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> updateDocument(@PathVariable Long id, @RequestBody HrEmployeeDocumentPayload payload) {
        employeeService.updateDocument(id, payload);
        return R.ok();
    }

    @SysLog("删除HR员工证件")
    @DeleteMapping("/documents/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> deleteDocument(@PathVariable Long id) {
        employeeService.deleteDocument(id);
        return R.ok();
    }

    @GetMapping("/{employeeId}/emergency-contacts")
    @SaCheckPermission("hr:employees:view")
    public R<List<HrEmergencyContactVO>> listContacts(@PathVariable Long employeeId) {
        return R.ok(employeeService.listEmergencyContacts(employeeId));
    }

    @SysLog("新增HR紧急联系人")
    @RepeatSubmit
    @PostMapping("/emergency-contacts")
    @SaCheckPermission("hr:employees:edit")
    public R<Long> createContact(@RequestBody HrEmergencyContactPayload payload) {
        return R.ok(employeeService.createEmergencyContact(payload));
    }

    @SysLog("修改HR紧急联系人")
    @PutMapping("/emergency-contacts/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> updateContact(@PathVariable Long id, @RequestBody HrEmergencyContactPayload payload) {
        employeeService.updateEmergencyContact(id, payload);
        return R.ok();
    }

    @SysLog("删除HR紧急联系人")
    @DeleteMapping("/emergency-contacts/{id}")
    @SaCheckPermission("hr:employees:edit")
    public R<Void> deleteContact(@PathVariable Long id) {
        employeeService.deleteEmergencyContact(id);
        return R.ok();
    }
}
