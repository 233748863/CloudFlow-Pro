package com.cloudflow.crm.controller.inner;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.datasource.runtime.DataSourceApplyRequest;
import com.cloudflow.common.datasource.runtime.DataSourceControlSignature;
import com.cloudflow.common.datasource.runtime.DataSourceInstanceIdentity;
import com.cloudflow.common.datasource.runtime.DataSourceRuntimeManager;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.oauth2.OAuthFailure;
import com.cloudflow.common.security.oauth2.OAuthIdentity;
import com.cloudflow.common.security.oauth2.OAuthResourceContext;
import com.cloudflow.common.security.oauth2.OAuthResources;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.dto.CrmCustomerQueryDTO;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmLeadService;
import com.cloudflow.crm.service.remote.OAuthVerificationClient;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;

@RestController
@RequestMapping("/inner/crm")
@RequiredArgsConstructor
public class CrmSystemRuntimeController {
    private final DataSourceControlSignature signature;
    private final DataSourceInstanceIdentity identity;
    private final DataSourceRuntimeManager runtime;
    private final OAuthVerificationClient verifier;
    private final CrmCustomerMapper customers;
    private final ICrmCustomerService crmCustomerService;
    private final ICrmLeadService crmLeadService;

    @PostMapping("/data-source/apply")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "按获准版本应用动态数据源", logParams = false)
    public R<DataSourceRuntimeManager.ApplyResult> applyVersion(@RequestBody DataSourceApplyRequest command,
            HttpServletRequest request) {
        signature.verify("/inner/crm/data-source/apply", identity.key(),
                request.getHeader(SecurityConstants.FROM_SERVICE_HEADER), request.getRemoteAddr(),
                request.getHeader(DataSourceControlSignature.TIME_HEADER),
                request.getHeader(DataSourceControlSignature.NONCE_HEADER),
                request.getHeader(DataSourceControlSignature.TARGET_HEADER),
                request.getHeader(DataSourceControlSignature.SIGNATURE_HEADER), command);
        return R.ok(runtime.applyVersion(command));
    }

    @PostMapping("/oauth2/customers/query")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方客户范围查询", logParams = false)
    public R<PageResult<OAuthResources.Customer>> query(@RequestBody OAuthResources.CustomerQuery request) {
        if (request.pageNum() < 1 || request.pageNum() > 1000000 || request.pageSize() < 1 || request.pageSize() > 100
                || request.name() != null && request.name().length() > 100) {
            throw OAuthFailure.invalid("客户查询参数不合法");
        }
        OAuthIdentity oauthIdentity = identity(request.tokenHash());
        return OAuthResourceContext.read(oauthIdentity, "crm.customer.read", () -> {
            CrmCustomerQueryDTO query = new CrmCustomerQueryDTO();
            query.setCustomerName(request.name());
            Page<CrmCustomer> page = customers.selectPageByDataScope(new Page<>(request.pageNum(), request.pageSize()), query, scope(oauthIdentity));
            return R.ok(new PageResult<>(page.getRecords().stream().map(CrmSystemRuntimeController::view).toList(), page.getTotal(), page.getCurrent(), page.getSize()));
        });
    }

    @PostMapping("/oauth2/customer")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方客户只读详情", logParams = false)
    public R<OAuthResources.Customer> detail(@RequestBody OAuthResources.CustomerRequest request) {
        if (request.customerId() == null || request.customerId() <= 0) {
            throw OAuthFailure.invalid("客户编号不合法");
        }
        OAuthIdentity oauthIdentity = identity(request.tokenHash());
        return OAuthResourceContext.read(oauthIdentity, "crm.customer.read", () -> {
            CrmCustomer customer = customers.selectByIdWithDataScope(request.customerId(), scope(oauthIdentity));
            if (customer == null || !oauthIdentity.tenantId().equals(customer.getTenantId())) {
                throw OAuthFailure.forbidden();
            }
            return R.ok(view(customer));
        });
    }

    @PostMapping("/oauth2/customer/create")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方创建CRM客户", logParams = false)
    public R<OAuthResources.CreatedResource> createCustomer(@RequestBody OAuthResources.CustomerCreateRequest request) {
        if (request == null || request.customerName() == null || request.customerName().isBlank()
                || request.customerName().length() > 120) {
            throw OAuthFailure.invalid("客户名称必填且不能超过120字符");
        }
        OAuthIdentity oauthIdentity = identity(request.tokenHash());
        return OAuthResourceContext.read(oauthIdentity, "crm.customer.write", () -> {
            CrmCustomer entity = new CrmCustomer();
            entity.setCustomerName(request.customerName().trim());
            entity.setCustomerType(request.customerType() == null || request.customerType().isBlank()
                    ? "ENTERPRISE" : request.customerType().trim());
            entity.setIndustry(request.industry());
            entity.setPhone(request.phone());
            entity.setRemark(request.remark());
            entity.setOwnerId(oauthIdentity.userId());
            entity.setDeptId(oauthIdentity.deptId());
            crmCustomerService.createCustomer(entity);
            return R.ok(new OAuthResources.CreatedResource(
                    entity.getCustomerId(), entity.getCustomerCode(), entity.getStatus()));
        });
    }

    @PostMapping("/oauth2/lead/create")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方写入CRM线索", logParams = false)
    public R<OAuthResources.CreatedResource> createLead(@RequestBody OAuthResources.LeadCreateRequest request) {
        if (request == null || request.leadName() == null || request.leadName().isBlank()
                || request.leadName().length() > 120) {
            throw OAuthFailure.invalid("线索名称必填且不能超过120字符");
        }
        OAuthIdentity oauthIdentity = identity(request.tokenHash());
        return OAuthResourceContext.read(oauthIdentity, "crm.lead.write", () -> {
            CrmLead lead = new CrmLead();
            lead.setLeadName(request.leadName().trim());
            lead.setCompanyName(request.companyName());
            lead.setPhone(request.phone());
            lead.setMobile(request.phone());
            lead.setEmail(request.email());
            lead.setSource(request.source() == null || request.source().isBlank() ? "OPEN_API" : request.source().trim());
            lead.setRemark(request.remark());
            lead.setOwnerId(oauthIdentity.userId());
            lead.setDeptId(oauthIdentity.deptId());
            crmLeadService.createLead(lead);
            return R.ok(new OAuthResources.CreatedResource(lead.getLeadId(), lead.getLeadNo(), lead.getStatus()));
        });
    }

    private OAuthIdentity identity(String hash) {
        R<OAuthIdentity> result = verifier.verify(new OAuthResources.Verification(hash));
        if (result == null || !result.isSuccess() || result.getData() == null || !hash.equals(result.getData().tokenHash())) {
            throw OAuthFailure.unauthenticated();
        }
        return result.getData();
    }

    private static DataScope scope(OAuthIdentity identity) {
        DataScope scope = DataScopeUtils.listScope("dept_id", "owner_id");
        if (identity.dsType() == 0) {
            scope.setSkip(true);
        } else if (identity.dsType() == 4) {
            scope.setUserId(identity.userId());
        } else if (!identity.deptIds().isEmpty()) {
            scope.setDeptList(new ArrayList<>(identity.deptIds()));
        } else {
            scope.setUserId(-1L);
        }
        return scope;
    }

    private static OAuthResources.Customer view(CrmCustomer customer) {
        return new OAuthResources.Customer(customer.getCustomerId(), customer.getCustomerCode(), customer.getCustomerName(),
                customer.getCustomerType(), customer.getIndustry(), customer.getStatus());
    }
}
