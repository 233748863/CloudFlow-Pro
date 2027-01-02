package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.dto.CrmCreditSubmitDTO;
import com.cloudflow.crm.domain.dto.CrmCustomerAssignDTO;
import com.cloudflow.crm.domain.dto.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.dto.CrmCustomerSaveDTO;
import com.cloudflow.crm.domain.dto.CrmDuplicateCheckRequest;
import com.cloudflow.crm.domain.dto.CrmPoolReasonDTO;
import com.cloudflow.crm.domain.dto.CrmReceivableConfirmDTO;
import com.cloudflow.crm.domain.dto.CrmRemarkDTO;
import com.cloudflow.crm.domain.dto.CrmTerritoryDTO;
import com.cloudflow.crm.domain.vo.CrmCreditViewVO;
import com.cloudflow.crm.domain.vo.CrmCustomerPoolLogVO;
import com.cloudflow.crm.domain.vo.CrmCustomerSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmCustomerVO;
import com.cloudflow.crm.domain.vo.CrmCustomerWorkspaceVO;
import com.cloudflow.crm.domain.vo.CrmDashboardSummaryVO;
import com.cloudflow.crm.domain.vo.CrmDuplicateCheckResultVO;
import com.cloudflow.crm.domain.vo.CrmTerritoryVO;
import com.cloudflow.crm.service.ICrmApprovalService;
import com.cloudflow.crm.service.ICrmCrossModuleDraftService;
import com.cloudflow.crm.service.ICrmCustomerPoolService;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmCustomerWorkspaceService;
import com.cloudflow.crm.service.impl.CrmCreditService;
import com.cloudflow.crm.service.impl.CrmDuplicateCheckService;
import com.cloudflow.crm.service.impl.CrmSensitiveAccessService;
import com.cloudflow.crm.service.impl.CrmTerritoryService;
import com.cloudflow.crm.service.remote.RemoteOaService;
import com.cloudflow.crm.support.CrmControllerConverter;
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

/**
 * CRM 客户、公海池、客户信用额度与销售区域控制器（合并原 CrmCustomerPoolController、CrmCreditController、CrmTerritoryController；
 * 已移除 PRD §1.1.4 #4 规定的孤儿端点 POST /customer/{id}/workspace/contract-draft）。
 */
@RestController
@SaCheckLogin
@RequiredArgsConstructor
public class CrmCustomerController {

    private final ICrmCustomerService crmCustomerService;
    private final ICrmCustomerWorkspaceService crmCustomerWorkspaceService;
    private final ICrmCrossModuleDraftService crmCrossModuleDraftService;
    private final ICrmCustomerPoolService crmCustomerPoolService;
    private final ICrmApprovalService crmApprovalService;
    private final CrmCreditService creditService;
    private final CrmTerritoryService territoryService;
    private final CrmSensitiveAccessService crmSensitiveAccessService;
    private final CrmDuplicateCheckService duplicateCheckService;

    @GetMapping("/customer/list")
    @SaCheckPermission("crm:customer:list")
    public R<PageResult<CrmCustomerVO>> list(CrmCustomerQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmCustomerService.queryPage(query, pageQuery),
                CrmControllerConverter::toCustomerVO));
    }

    @GetMapping("/customer/{id}")
    @SaCheckPermission("crm:customer:list")
    public R<CrmCustomerVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(CrmControllerConverter.toCustomerVO(crmCustomerService.getAccessibleCustomer(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/customer/{id}/sensitive")
    @SaCheckPermission("crm:customer:list")
    public R<CrmCustomerSensitiveVO> getSensitive(@PathVariable("id") Long id,
                                                  @RequestParam(value = "scene", defaultValue = "VIEW") String scene) {
        try {
            return R.ok(crmSensitiveAccessService.revealCustomerSensitive(id, scene));
        } catch (IllegalArgumentException e) {
            return R.fail(400, e.getMessage());
        }
    }

    @GetMapping("/customer/{id}/workspace")
    @SaCheckPermission("crm:customer:list")
    public R<CrmCustomerWorkspaceVO> workspace(@PathVariable("id") Long id) {
        try {
            return R.ok(crmCustomerWorkspaceService.getWorkspace(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/customer/dashboard/summary")
    @SaCheckPermission("crm:dashboard:view")
    public R<CrmDashboardSummaryVO> dashboardSummary() {
        return R.ok(crmCustomerWorkspaceService.getDashboardSummary());
    }

    @RepeatSubmit
    @PostMapping("/customer/{id}/workspace/project-draft")
    @SaCheckPermission("crm:project:draft")
    public R<Long> createWorkspaceProjectDraft(@PathVariable("id") Long id,
                                               @RequestBody RemoteOaService.ProjectDraftRequest request) {
        try {
            return R.ok(crmCrossModuleDraftService.createProjectDraft(id, request));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @RepeatSubmit
    @PostMapping("/customer/{id}/workspace/budget-draft")
    @SaCheckPermission("crm:budget:draft")
    public R<Void> createWorkspaceBudgetDraft(@PathVariable("id") Long id,
                                              @RequestBody RemoteOaService.BudgetDraftRequest request) {
        try {
            return R.result(crmCrossModuleDraftService.createBudgetDraft(id, request));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @RepeatSubmit
    @PostMapping("/customer/{id}/workspace/invoice-draft")
    @SaCheckPermission("crm:invoice:draft")
    public R<Void> createWorkspaceInvoiceDraft(@PathVariable("id") Long id,
                                               @RequestBody RemoteOaService.InvoiceDraftRequest request) {
        try {
            return R.result(crmCrossModuleDraftService.createInvoiceDraft(id, request));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PutMapping("/customer/{id}/workspace/invoice/{invoiceId}/bind")
    @SaCheckPermission("crm:invoice:bind")
    public R<Void> bindWorkspaceInvoice(@PathVariable("id") Long id,
                                        @PathVariable("invoiceId") Long invoiceId,
                                        @RequestBody RemoteOaService.InvoiceBindRequest request) {
        try {
            return R.result(crmCrossModuleDraftService.bindInvoice(id, invoiceId, request));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @RepeatSubmit
    @PostMapping("/customer/{id}/workspace/invoice/{invoiceId}/void")
    @SaCheckPermission("crm:invoice:void")
    public R<Void> voidWorkspaceInvoice(@PathVariable("id") Long id,
                                        @PathVariable("invoiceId") Long invoiceId,
                                        @RequestBody(required = false) CrmRemarkDTO body) {
        try {
            String remark = body == null ? null : body.getRemark();
            return R.result(crmCrossModuleDraftService.voidInvoice(id, invoiceId, remark));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @RepeatSubmit
    @PostMapping("/customer/{id}/workspace/receivable/{receivableId}/confirm")
    @SaCheckPermission("crm:receivable:confirm")
    public R<Void> confirmWorkspaceReceivable(@PathVariable("id") Long id,
                                              @PathVariable("receivableId") Long receivableId,
                                              @RequestBody CrmReceivableConfirmDTO dto) {
        try {
            return R.result(crmCrossModuleDraftService.confirmReceivable(id, receivableId, dto.version()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/customer/duplicate-check")
    @SaCheckPermission("crm:customer:list")
    public R<CrmDuplicateCheckResultVO> duplicateCheck(@RequestBody CrmDuplicateCheckRequest request) {
        return R.ok(duplicateCheckService.check(request));
    }

    @SysLog("新增CRM客户")
    @RepeatSubmit
    @PostMapping("/customer")
    @SaCheckPermission("crm:customer:add")
    public R<Void> add(@RequestBody CrmCustomerSaveDTO customer) {
        try {
            return R.result(crmCustomerService.createCustomer(CrmControllerConverter.toCustomerEntity(customer)));
        } catch (IllegalArgumentException exception) {
            return R.fail(400, exception.getMessage());
        }
    }

    @SysLog("修改CRM客户")
    @PutMapping("/customer")
    @SaCheckPermission("crm:customer:edit")
    public R<Void> edit(@RequestBody CrmCustomerSaveDTO customer) {
        try {
            return R.result(crmCustomerService.updateCustomer(CrmControllerConverter.toCustomerEntity(customer)));
        } catch (IllegalArgumentException exception) {
            return R.fail(400, exception.getMessage());
        }
    }

    @SysLog("删除CRM客户")
    @DeleteMapping("/customer/{ids}")
    @SaCheckPermission("crm:customer:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        return crmCustomerService.deleteCustomers(ids) ? R.ok() : R.fail("删除失败");
    }

    @GetMapping("/customer-pool/list")
    @SaCheckPermission("crm:customer-pool:list")
    public R<PageResult<CrmCustomerVO>> poolList(CrmCustomerQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmCustomerPoolService.queryPool(CrmControllerConverter.toCustomerQueryEntity(query), pageQuery),
                CrmControllerConverter::toCustomerVO));
    }

    @GetMapping("/customer-pool/logs")
    @SaCheckPermission("crm:customer-pool:list")
    public R<PageResult<CrmCustomerPoolLogVO>> poolLogs(@RequestParam(value = "customerId", required = false) Long customerId,
                                                        PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmCustomerPoolService.listLogs(customerId, pageQuery),
                CrmControllerConverter::toCustomerPoolLogVO));
    }

    @SysLog("释放客户到公海")
    @RepeatSubmit
    @PostMapping({"/customer-pool/{customerId}/release", "/customer/pool/{customerId}/release"})
    @SaCheckPermission("crm:approval:customer-claim")
    public R<Long> release(@PathVariable("customerId") Long customerId,
                           @RequestBody(required = false) CrmPoolReasonDTO body) {
        try {
            String reason = body == null ? null : body.getReason();
            return R.ok(crmApprovalService.submitCustomerClaim(customerId, "RELEASE", reason));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("从公海抢单")
    @RepeatSubmit
    @PostMapping({"/customer-pool/{customerId}/claim", "/customer/pool/{customerId}/claim"})
    @SaCheckPermission("crm:approval:customer-claim")
    public R<Long> claim(@PathVariable("customerId") Long customerId,
                         @RequestBody(required = false) CrmPoolReasonDTO body) {
        try {
            String reason = body == null ? null : body.getReason();
            return R.ok(crmApprovalService.submitCustomerClaim(customerId, "CLAIM", reason));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("指派公海客户")
    @RepeatSubmit
    @PostMapping("/customer-pool/assign")
    @SaCheckPermission("crm:customer-pool:assign")
    public R<Void> assign(@RequestBody CrmCustomerAssignDTO assignDTO) {
        try {
            return R.result(crmCustomerPoolService.assignFromPool(assignDTO));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("触发客户自动回收")
    @RepeatSubmit
    @PostMapping("/customer-pool/auto-release")
    @SaCheckPermission("crm:customer-pool:auto-release")
    public R<Integer> autoRelease() {
        return R.ok(crmCustomerPoolService.triggerAutoRelease());
    }

    @GetMapping("/credit/customer/{customerId}")
    @SaCheckPermission("crm:credit:query")
    public R<CrmCreditViewVO> creditDetail(@PathVariable("customerId") Long customerId) {
        return R.ok(CrmControllerConverter.toCreditViewVO(creditService.view(customerId)));
    }

    @SysLog("提交客户额度审批")
    @PostMapping("/credit/customer/{customerId}/submit")
    @SaCheckPermission("crm:credit:edit")
    @RepeatSubmit
    public R<Long> submitCredit(@PathVariable("customerId") Long customerId,
                                @RequestBody CrmCreditSubmitDTO request) {
        return R.ok(creditService.submit(customerId, CrmControllerConverter.toCustomerCreditEntity(request)));
    }

    @SysLog("设置客户额度例外放行")
    @PostMapping("/credit/customer/{customerId}/bypass")
    @SaCheckPermission("crm:credit:bypass")
    @RepeatSubmit
    public R<Void> bypassCredit(@PathVariable("customerId") Long customerId,
                                @RequestBody CrmCreditSubmitDTO request) {
        creditService.bypass(customerId, CrmControllerConverter.toCustomerCreditEntity(request));
        return R.ok();
    }

    @GetMapping("/territory/tree")
    @SaCheckPermission("crm:territory:list")
    public R<List<CrmTerritoryVO>> listTerritories(@RequestParam(required = false) Long parentId) {
        return R.ok(CrmControllerConverter.mapList(
                territoryService.list(parentId),
                CrmControllerConverter::toTerritoryVO));
    }

    @SysLog("保存销售区域")
    @PostMapping("/territory")
    @RepeatSubmit
    @SaCheckPermission("crm:territory:edit")
    public R<CrmTerritoryVO> saveTerritory(@RequestBody CrmTerritoryDTO node) {
        return R.ok(CrmControllerConverter.toTerritoryVO(
                territoryService.save(CrmControllerConverter.toTerritoryEntity(node))));
    }

    @SysLog("删除销售区域")
    @DeleteMapping("/territory/{id}")
    @SaCheckPermission("crm:territory:remove")
    public R<Void> deleteTerritory(@PathVariable("id") Long id) {
        territoryService.delete(id);
        return R.ok();
    }
}
