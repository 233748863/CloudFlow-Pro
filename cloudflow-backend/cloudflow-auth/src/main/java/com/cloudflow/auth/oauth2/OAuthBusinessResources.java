package com.cloudflow.auth.oauth2;

import com.cloudflow.auth.saas.mapper.SysUsageMeteringMapper;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.feature.RequireFeature;
import com.cloudflow.common.redis.metering.TenantUsageRecorder;
import com.cloudflow.common.security.oauth2.OAuthContext;
import com.cloudflow.common.security.oauth2.OAuthFailure;
import com.cloudflow.common.security.oauth2.OAuthIdentity;
import com.cloudflow.common.security.oauth2.OAuthResources;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class OAuthBusinessResources {
    private final OAuthCrmResourceClient crm;
    private final OAuthWorkflowResourceClient workflow;
    private final OAuthOaResourceClient oa;
    private final OAuthHrResourceClient hr;
    private final OAuthRateLimits limits;

    @Autowired(required = false)
    private SysUsageMeteringMapper meteringMapper;

    @Autowired(required = false)
    private TenantUsageRecorder usageRecorder;

    public PageResult<OAuthResources.Customer> customers(int pageNum, int pageSize, String name) {
        OAuthIdentity identity = require("crm.customer.read");
        OAuthClientRules.page(pageNum, pageSize);
        if (name != null && name.length() > 100) throw OAuthFailure.invalid("客户名称不能超过100字符");
        return invokeAndMeter(identity, "crm.customer.read", "GET",
                () -> crm.query(new OAuthResources.CustomerQuery(identity.tokenHash(), pageNum, pageSize, name)));
    }

    public OAuthResources.Customer customer(Long customerId) {
        OAuthIdentity identity = require("crm.customer.read");
        if (customerId == null || customerId <= 0) throw OAuthFailure.invalid("客户编号不合法");
        return invokeAndMeter(identity, "crm.customer.read", "GET",
                () -> crm.detail(new OAuthResources.CustomerRequest(identity.tokenHash(), customerId)));
    }

    @RequireFeature(value = "v2.openapi.write", message = "当前企业未开通开放平台跨模块写入能力")
    public OAuthResources.CreatedResource createCustomer(
            String customerName, String customerType, String industry, String phone, String remark) {
        OAuthIdentity identity = require("crm.customer.write");
        if (customerName == null || customerName.isBlank() || customerName.length() > 120) {
            throw OAuthFailure.invalid("客户名称必填且不能超过120字符");
        }
        return invokeAndMeter(identity, "crm.customer.write", "POST",
                () -> crm.createCustomer(new OAuthResources.CustomerCreateRequest(
                        identity.tokenHash(), customerName.trim(), customerType, industry, phone, remark)));
    }

    @RequireFeature(value = "v2.openapi.write", message = "当前企业未开通开放平台跨模块写入能力")
    public OAuthResources.CreatedResource createLead(
            String leadName, String companyName, String phone, String email, String source, String remark) {
        OAuthIdentity identity = require("crm.lead.write");
        if (leadName == null || leadName.isBlank() || leadName.length() > 120) {
            throw OAuthFailure.invalid("线索名称必填且不能超过120字符");
        }
        return invokeAndMeter(identity, "crm.lead.write", "POST",
                () -> crm.createLead(new OAuthResources.LeadCreateRequest(
                        identity.tokenHash(), leadName.trim(), companyName, phone, email, source, remark)));
    }

    public OAuthResources.Instance instance(String instanceId) {
        OAuthIdentity identity = require("workflow.instance.read");
        if (instanceId == null || !instanceId.matches("[A-Za-z0-9_-]{1,64}")) throw OAuthFailure.invalid("流程编号不合法");
        return invokeAndMeter(identity, "workflow.instance.read", "GET",
                () -> workflow.detail(new OAuthResources.InstanceRequest(identity.tokenHash(), instanceId)));
    }

    public PageResult<OAuthResources.ContractSummary> contracts(int pageNum, int pageSize, String keyword, String status) {
        OAuthIdentity identity = require("oa.contract.read");
        OAuthClientRules.page(pageNum, pageSize);
        if (keyword != null && keyword.length() > 100) throw OAuthFailure.invalid("合同关键字不能超过100字符");
        return invokeAndMeter(identity, "oa.contract.read", "GET",
                () -> oa.queryContracts(new OAuthResources.ContractQuery(identity.tokenHash(), pageNum, pageSize, keyword, status)));
    }

    @RequireFeature(value = "v2.openapi.write", message = "当前企业未开通开放平台跨模块写入能力")
    public OAuthResources.CreatedResource createExpense(String title, BigDecimal amount, String expenseType, String remark) {
        OAuthIdentity identity = require("oa.expense.write");
        if (title == null || title.isBlank() || title.length() > 200 || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw OAuthFailure.invalid("报销标题（≤200字符）与正数金额不能为空");
        }
        return invokeAndMeter(identity, "oa.expense.write", "POST",
                () -> oa.createExpense(new OAuthResources.ExpenseCreateRequest(
                        identity.tokenHash(), title.trim(), amount, expenseType, remark)));
    }

    public PageResult<OAuthResources.EmployeeDirectoryItem> employees(int pageNum, int pageSize, String keyword) {
        OAuthIdentity identity = require("hr.employee.read");
        OAuthClientRules.page(pageNum, pageSize);
        if (keyword != null && keyword.length() > 100) throw OAuthFailure.invalid("员工关键字不能超过100字符");
        return invokeAndMeter(identity, "hr.employee.read", "GET",
                () -> hr.queryEmployees(new OAuthResources.EmployeeQuery(identity.tokenHash(), pageNum, pageSize, keyword)));
    }

    private OAuthIdentity require(String scope) {
        OAuthContext.requireScope(scope);
        OAuthIdentity identity = OAuthContext.require();
        limits.resource(identity.tokenHash());
        return identity;
    }

    private <Result> Result invokeAndMeter(
            OAuthIdentity identity,
            String scopeCode,
            String httpMethod,
            Supplier<R<Result>> operation) {
        boolean failed = false;
        try {
            return read(operation);
        } catch (RuntimeException ex) {
            failed = true;
            throw ex;
        } finally {
            recordUsageSafe(identity, scopeCode, httpMethod, failed);
        }
    }

    private void recordUsageSafe(OAuthIdentity identity, String scopeCode, String httpMethod, boolean failed) {
        if (identity == null || identity.tenantId() == null) {
            return;
        }
        try {
            if (usageRecorder != null) {
                usageRecorder.increment(identity.tenantId(), TenantUsageRecorder.METRIC_OPEN_API_CALLS, 1L);
            }
            if (meteringMapper != null && identity.clientId() != null) {
                meteringMapper.upsertOAuthClientDailyUsage(
                        identity.tenantId(),
                        identity.clientId(),
                        LocalDate.now(),
                        scopeCode,
                        httpMethod,
                        1L,
                        failed ? 1L : 0L,
                        LocalDateTime.now());
            }
        } catch (Exception e) {
            log.debug("记录 OAuth2 客户端用量失败(降级忽略): clientId={}, err={}", identity.clientId(), e.getMessage());
        }
    }

    private static <Result> Result read(Supplier<R<Result>> operation) {
        R<Result> response;
        try { response = operation.get(); }
        catch (feign.FeignException failure) {
            if (failure.status() == 401) throw OAuthFailure.unauthenticated();
            if (failure.status() == 403 || failure.status() == 404) throw OAuthFailure.forbidden();
            throw unavailable();
        }
        if (response == null || !response.isSuccess() || response.getData() == null) {
            if (response != null && response.getCode() == 401) throw OAuthFailure.unauthenticated();
            if (response != null && (response.getCode() == 403 || response.getCode() == 404)) throw OAuthFailure.forbidden();
            throw unavailable();
        }
        return response.getData();
    }

    private static OAuthFailure unavailable() { return new OAuthFailure("temporarily_unavailable", "授权业务接口暂不可用", 503); }
}
