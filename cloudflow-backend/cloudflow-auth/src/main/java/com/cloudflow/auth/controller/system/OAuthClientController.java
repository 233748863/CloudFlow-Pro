package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.oauth2.OAuthClientRequest;
import com.cloudflow.auth.oauth2.OAuthClientService;
import com.cloudflow.auth.oauth2.OAuthViews;
import com.cloudflow.auth.saas.mapper.SysUsageMeteringMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import com.cloudflow.common.tenant.TenantContext;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/system/oauth2/client")
@RequiredArgsConstructor
public class OAuthClientController {
    private final OAuthClientService service;
    private final SysUsageMeteringMapper meteringMapper;

    @ModelAttribute
    public void headers(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("X-Content-Type-Options", "nosniff");
    }

    @GetMapping("/list")
    @SaCheckPermission("system:oauth2:client:list")
    @RateLimiter(key = "oauth2:client:list", time = 60, count = 30, limitType = LimitType.USER)
    public R<OAuthViews.Overview> list(@RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) { return R.ok(service.list(pageNum, pageSize)); }

    @PostMapping
    @SaCheckPermission("system:oauth2:client:manage")
    @RepeatSubmit
    @RateLimiter(key = "oauth2:client:manage", time = 60, count = 20, limitType = LimitType.USER)
    @SysLog(value = "新增第三方客户端", logParams = false)
    public R<OAuthViews.Created> create(@RequestBody @Valid OAuthClientRequest request) { return R.ok(service.create(request)); }

    @PutMapping
    @SaCheckPermission("system:oauth2:client:manage")
    @RepeatSubmit
    @RateLimiter(key = "oauth2:client:manage", time = 60, count = 20, limitType = LimitType.USER)
    @SysLog(value = "修改第三方客户端", logParams = false)
    public R<OAuthViews.Client> update(@RequestBody @Valid OAuthClientRequest request) { return R.ok(service.update(request)); }

    @PostMapping("/{clientId}/disable")
    @SaCheckPermission("system:oauth2:client:manage")
    @RepeatSubmit
    @RateLimiter(key = "oauth2:client:manage", time = 60, count = 20, limitType = LimitType.USER)
    @SysLog(value = "停用第三方客户端", logParams = false)
    public R<OAuthViews.Client> disable(@PathVariable Long clientId, @RequestBody OAuthViews.Version request) {
        return R.ok(service.disable(clientId, request == null ? null : request.version()));
    }

    @PostMapping("/{clientId}/rotate-secret")
    @SaCheckPermission("system:oauth2:client:manage")
    @RepeatSubmit
    @RateLimiter(key = "oauth2:client:manage", time = 60, count = 10, limitType = LimitType.USER)
    @SysLog(value = "轮换第三方客户端密钥", logParams = false)
    public R<OAuthViews.Created> rotateSecret(@PathVariable Long clientId, @RequestBody OAuthViews.Version request) {
        return R.ok(service.rotateSecret(clientId, request == null ? null : request.version()));
    }

    @GetMapping("/{clientId}/usage")
    @SaCheckPermission("system:oauth2:client:list")
    public R<ClientUsageSummaryVO> clientUsage(
            @PathVariable Long clientId,
            @RequestParam(defaultValue = "14") int days) {
        Long tenantId = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : UserContext.getTenantId();
        int window = Math.max(1, Math.min(90, days));
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(window - 1L);
        List<SysUsageMeteringMapper.OAuthClientUsageRow> rows = meteringMapper.selectOAuthClientUsage(tenantId, clientId, start, end);
        long totalCalls = 0L;
        long totalErrors = 0L;
        if (rows != null) {
            for (SysUsageMeteringMapper.OAuthClientUsageRow row : rows) {
                totalCalls += row.callCount() == null ? 0L : row.callCount();
                totalErrors += row.errorCount() == null ? 0L : row.errorCount();
            }
        }
        return R.ok(new ClientUsageSummaryVO(clientId, window, totalCalls, totalErrors, rows == null ? List.of() : rows));
    }

    @GetMapping("/openapi-catalog")
    @SaCheckPermission("system:oauth2:client:list")
    public R<List<OpenApiEndpointSpecVO>> openApiCatalog() {
        return R.ok(List.of(
                new OpenApiEndpointSpecVO("SYSTEM", "GET", "/auth/oauth2/userinfo", "profile", "获取授权用户基本资料", 300, ""),
                new OpenApiEndpointSpecVO("SYSTEM", "GET", "/auth/oauth2/api/system/tenant", "system.tenant.read", "获取当前企业租户摘要", 300, ""),
                new OpenApiEndpointSpecVO("CRM", "GET", "/auth/oauth2/api/crm/customer", "crm.customer.read", "分页查询可见范围客户", 300, "?pageNum=1&pageSize=20"),
                new OpenApiEndpointSpecVO("CRM", "POST", "/auth/oauth2/api/crm/customer", "crm.customer.write", "创建标准企业客户档案", 120, "{\"customerName\":\"星辰科技\",\"customerType\":\"ENTERPRISE\",\"industry\":\"SaaS\"}"),
                new OpenApiEndpointSpecVO("CRM", "POST", "/auth/oauth2/api/crm/lead", "crm.lead.write", "外部渠道写入销售线索", 120, "{\"leadName\":\"官网留资-张明\",\"companyName\":\"明光制造\",\"phone\":\"13800138000\"}"),
                new OpenApiEndpointSpecVO("WORKFLOW", "GET", "/auth/oauth2/api/workflow/instance/{instanceId}", "workflow.instance.read", "读取流程实例及可见表单字段", 300, ""),
                new OpenApiEndpointSpecVO("OA", "GET", "/auth/oauth2/api/oa/contract", "oa.contract.read", "分页查询可见范围OA合同摘要", 300, "?pageNum=1&pageSize=20&status=ACTIVE"),
                new OpenApiEndpointSpecVO("OA", "POST", "/auth/oauth2/api/oa/expense", "oa.expense.write", "外部费控推送OA报销草稿单", 120, "{\"title\":\"上海差旅机票报销\",\"amount\":1850.00,\"expenseType\":\"TRAVEL\"}"),
                new OpenApiEndpointSpecVO("HR", "GET", "/auth/oauth2/api/hr/employee", "hr.employee.read", "查询在职员工脱敏组织名录", 300, "?pageNum=1&pageSize=20")
        ));
    }

    public record ClientUsageSummaryVO(
            Long clientId,
            int windowDays,
            long totalCalls,
            long totalErrors,
            List<SysUsageMeteringMapper.OAuthClientUsageRow> dailyBreakdown) implements Serializable {
    }

    public record OpenApiEndpointSpecVO(
            String module,
            String method,
            String path,
            String scope,
            String description,
            int rateLimitPerMin,
            String samplePayload) implements Serializable {
    }
}
