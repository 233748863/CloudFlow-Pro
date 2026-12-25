package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.dto.CrmPoolReasonDTO;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerCreateDTO;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerDrawerVO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerPageVO;
import com.cloudflow.crm.service.CrmCustomerViewService;
import com.cloudflow.crm.service.ICrmApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CRM 客户高密度列表与 360 详情抽屉单接口聚合控制器（阶段 0 样板页 3）。
 */
@RestController
@RequestMapping("/customers")
@SaCheckLogin
@RequiredArgsConstructor
public class CrmCustomersV2Controller {

    private final CrmCustomerViewService crmCustomerViewService;
    private final ICrmApprovalService crmApprovalService;

    @GetMapping
    @SaCheckPermission("crm:customer:list")
    public R<CrmCustomerPageVO> listCustomers(@Valid CrmCustomerQueryDTO query) {
        return R.ok(crmCustomerViewService.queryCustomerPage(query));
    }

    @GetMapping("/{id}/drawer")
    @SaCheckPermission("crm:customer:list")
    public R<CrmCustomerDrawerVO> getCustomerDrawer(@PathVariable("id") Long id) {
        return R.ok(crmCustomerViewService.getCustomerDrawer(id));
    }

    @SysLog("新增CRM客户")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("crm:customer:add")
    public R<Long> createCustomer(@RequestBody @Valid CrmCustomerCreateDTO dto) {
        return R.ok(crmCustomerViewService.createCustomer(dto));
    }

    @SysLog("从公海抢单")
    @RepeatSubmit
    @PostMapping("/{id}/pool/claim")
    @SaCheckPermission("crm:approval:customer-claim")
    public R<Long> claimFromPool(@PathVariable("id") Long id,
                                 @RequestBody(required = false) CrmPoolReasonDTO body) {
        try {
            String reason = body == null ? null : body.getReason();
            return R.ok(crmApprovalService.submitCustomerClaim(id, "CLAIM", reason));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("释放客户到公海")
    @RepeatSubmit
    @PostMapping("/{id}/pool/release")
    @SaCheckPermission("crm:approval:customer-claim")
    public R<Long> releaseToPool(@PathVariable("id") Long id,
                                 @RequestBody(required = false) CrmPoolReasonDTO body) {
        try {
            String reason = body == null ? null : body.getReason();
            return R.ok(crmApprovalService.submitCustomerClaim(id, "RELEASE", reason));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }
}
