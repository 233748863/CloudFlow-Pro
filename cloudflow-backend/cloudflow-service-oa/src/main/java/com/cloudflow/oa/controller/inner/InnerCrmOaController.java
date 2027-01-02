package com.cloudflow.oa.controller.inner;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.OaProject;
import com.cloudflow.oa.domain.dto.inner.InnerCrmBudgetDraftDTO;
import com.cloudflow.oa.domain.dto.inner.InnerCrmInvoiceBindDTO;
import com.cloudflow.oa.domain.dto.inner.InnerCrmInvoiceDraftDTO;
import com.cloudflow.oa.domain.dto.inner.InnerCrmInvoiceVoidDTO;
import com.cloudflow.oa.domain.dto.inner.InnerCrmProjectDraftDTO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmBudgetVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmContractVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmInvoiceVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmProjectVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmWriteoffVO;
import com.cloudflow.oa.mapper.InnerCrmOaMapper;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.IOaInvoiceService;
import com.cloudflow.oa.service.IOaProjectService;
import com.cloudflow.oa.service.impl.OaCrmSupportService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * OA 供 CRM 服务调用的纯内部接口（解耦 CRM 跨库直查与直锁 oa_* 表）。
 */
@RestController
@RequestMapping("/inner/oa/crm")
@RequiredArgsConstructor
public class InnerCrmOaController {

    private static final int BATCH_CHUNK_SIZE = 500;
    private static final BigDecimal DEFAULT_WARN_THRESHOLD = new BigDecimal("0.80");
    private static final BigDecimal DEFAULT_ALERT_THRESHOLD = new BigDecimal("0.90");
    private static final BigDecimal DEFAULT_BLOCK_THRESHOLD = BigDecimal.ONE;

    private final InnerCrmOaMapper innerCrmOaMapper;
    private final IOaInvoiceService oaInvoiceService;
    private final IOaProjectService oaProjectService;
    private final IOaBudgetService oaBudgetService;
    private final OaCrmSupportService crmSupportService;

    @GetMapping("/contracts/{contractId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmContractVO> getContract(@PathVariable("contractId") Long contractId) {
        if (contractId == null || contractId <= 0) {
            return R.fail("合同ID无效");
        }
        Long tenantId = resolveTenantId();
        InnerCrmContractVO contract = innerCrmOaMapper.selectContractById(tenantId, contractId);
        return R.ok(contract);
    }

    @PostMapping("/contracts/by-ids")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmContractVO>> listContractsByIds(@RequestBody(required = false) List<Long> contractIds) {
        List<Long> validIds = normalizeIds(contractIds);
        if (validIds.isEmpty()) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmContractVO> result = new ArrayList<>();
        for (int start = 0; start < validIds.size(); start += BATCH_CHUNK_SIZE) {
            int end = Math.min(start + BATCH_CHUNK_SIZE, validIds.size());
            List<Long> chunk = validIds.subList(start, end);
            List<InnerCrmContractVO> rows = innerCrmOaMapper.selectContractsByIds(tenantId, chunk);
            if (rows != null && !rows.isEmpty()) {
                result.addAll(rows);
            }
        }
        return R.ok(result);
    }

    @GetMapping("/contracts/by-source")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmContractVO>> listContractsBySource(@RequestParam("sourceType") String sourceType,
                                                             @RequestParam("sourceId") Long sourceId) {
        if (!StringUtils.hasText(sourceType) || sourceId == null || sourceId <= 0) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmContractVO> rows = innerCrmOaMapper.selectContractsBySource(tenantId, sourceType.trim(), sourceId);
        return R.ok(rows == null ? List.of() : rows);
    }

    @GetMapping("/contracts/by-customer/{customerId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmContractVO>> listContractsByCustomer(@PathVariable("customerId") Long customerId) {
        if (customerId == null || customerId <= 0) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmContractVO> rows = innerCrmOaMapper.selectContractsByCustomer(tenantId, customerId);
        return R.ok(rows == null ? List.of() : rows);
    }

    @GetMapping("/invoices/{invoiceId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmInvoiceVO> getInvoice(@PathVariable("invoiceId") Long invoiceId) {
        if (invoiceId == null || invoiceId <= 0) {
            return R.fail("发票ID无效");
        }
        Long tenantId = resolveTenantId();
        InnerCrmInvoiceVO invoice = innerCrmOaMapper.selectInvoiceById(tenantId, invoiceId);
        return R.ok(invoice);
    }

    @GetMapping("/invoices/by-receivable/{receivableId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmInvoiceVO>> listInvoicesByReceivable(@PathVariable("receivableId") Long receivableId) {
        if (receivableId == null || receivableId <= 0) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmInvoiceVO> rows = innerCrmOaMapper.selectInvoicesByReceivable(tenantId, receivableId);
        return R.ok(rows == null ? List.of() : rows);
    }

    @GetMapping("/invoices/by-customer/{customerId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmInvoiceVO>> listInvoicesByCustomer(@PathVariable("customerId") Long customerId) {
        if (customerId == null || customerId <= 0) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmInvoiceVO> rows = innerCrmOaMapper.selectInvoicesByCustomer(tenantId, customerId);
        return R.ok(rows == null ? List.of() : rows);
    }

    @GetMapping("/invoices/writeoffs/{writeoffId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmWriteoffVO> getWriteoff(@PathVariable("writeoffId") Long writeoffId) {
        if (writeoffId == null || writeoffId <= 0) {
            return R.fail("核销ID无效");
        }
        Long tenantId = resolveTenantId();
        InnerCrmWriteoffVO writeoff = innerCrmOaMapper.selectWriteoffById(tenantId, writeoffId);
        return R.ok(writeoff);
    }

    @GetMapping("/invoices/pending-amount/{receivableId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<BigDecimal> getPendingAmount(@PathVariable("receivableId") Long receivableId) {
        if (receivableId == null || receivableId <= 0) {
            return R.ok(BigDecimal.ZERO);
        }
        Long tenantId = resolveTenantId();
        BigDecimal pending = crmSupportService.pendingWriteoffAmount(tenantId, receivableId);
        return R.ok(pending == null ? BigDecimal.ZERO : pending);
    }

    @PostMapping("/invoices/create")
    @RepeatSubmit
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Long> createInvoice(@RequestBody InnerCrmInvoiceDraftDTO request) {
        if (request == null) {
            return R.fail("发票草稿参数不能为空");
        }
        try {
            OaInvoice entity = request.toEntity();
            boolean created = oaInvoiceService.createInvoice(entity);
            if (!created || entity.getInvoiceId() == null) {
                return R.fail("创建发票失败");
            }
            return R.ok(entity.getInvoiceId());
        } catch (IllegalArgumentException ex) {
            return R.fail(ex.getMessage());
        }
    }

    @PutMapping("/invoices/{invoiceId}/bind")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Void> bindInvoice(@PathVariable("invoiceId") Long invoiceId,
                               @RequestBody InnerCrmInvoiceBindDTO request) {
        if (invoiceId == null || invoiceId <= 0 || request == null) {
            return R.fail("发票绑定参数不能为空");
        }
        try {
            OaInvoice binding = request.toEntity();
            boolean updated = oaInvoiceService.bindInvoice(invoiceId, binding);
            return R.result(updated);
        } catch (IllegalArgumentException ex) {
            return R.fail(ex.getMessage());
        }
    }

    @PostMapping("/invoices/{invoiceId}/void")
    @RepeatSubmit
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Void> voidInvoice(@PathVariable("invoiceId") Long invoiceId,
                               @RequestBody(required = false) InnerCrmInvoiceVoidDTO request) {
        if (invoiceId == null || invoiceId <= 0) {
            return R.fail("发票ID无效");
        }
        try {
            String remark = request == null ? null : request.resolveRemark();
            boolean updated = oaInvoiceService.voidInvoice(invoiceId, remark);
            return R.result(updated);
        } catch (IllegalArgumentException ex) {
            return R.fail(ex.getMessage());
        }
    }

    @GetMapping("/projects/by-customer/{customerId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmProjectVO>> listProjectsByCustomer(@PathVariable("customerId") Long customerId) {
        if (customerId == null || customerId <= 0) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmProjectVO> rows = innerCrmOaMapper.selectProjectsByCustomer(tenantId, customerId);
        return R.ok(rows == null ? List.of() : rows);
    }

    @PostMapping("/projects/create")
    @RepeatSubmit
    @Inner(allowedServices = {"cloudflow-service-crm", "cloudflow-auth"})
    public R<Long> createProject(@RequestBody InnerCrmProjectDraftDTO request) {
        if (request == null) {
            return R.fail("项目草稿参数不能为空");
        }
        try {
            OaProject project = request.toEntity();
            Long projectId = oaProjectService.createProject(project);
            return R.ok(projectId);
        } catch (IllegalArgumentException ex) {
            return R.fail(ex.getMessage());
        }
    }

    @PostMapping("/budgets/by-projects")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmBudgetVO>> listBudgetsByProjects(@RequestBody(required = false) List<Long> projectIds) {
        List<Long> validIds = normalizeIds(projectIds);
        if (validIds.isEmpty()) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmBudgetVO> result = new ArrayList<>();
        for (int start = 0; start < validIds.size(); start += BATCH_CHUNK_SIZE) {
            int end = Math.min(start + BATCH_CHUNK_SIZE, validIds.size());
            List<Long> chunk = validIds.subList(start, end);
            List<InnerCrmBudgetVO> rows = innerCrmOaMapper.selectBudgetsByProjectIds(tenantId, chunk);
            if (rows != null && !rows.isEmpty()) {
                for (InnerCrmBudgetVO budget : rows) {
                    budget.setThresholdStatus(resolveThresholdStatus(budget));
                }
                result.addAll(rows);
            }
        }
        return R.ok(result);
    }

    @PostMapping("/budgets/create")
    @RepeatSubmit
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Void> createBudget(@RequestBody InnerCrmBudgetDraftDTO request) {
        if (request == null) {
            return R.fail("预算草稿参数不能为空");
        }
        try {
            OaBudgetPlan plan = request.toEntity();
            boolean created = oaBudgetService.createBudget(plan, request.toLineEntities());
            return R.result(created);
        } catch (IllegalArgumentException ex) {
            return R.fail(ex.getMessage());
        }
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null || tenantId <= 0) {
            throw new IllegalStateException("OA 内部接口查询缺少租户上下文");
        }
        return tenantId;
    }

    private List<Long> normalizeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null && id > 0) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    private String resolveThresholdStatus(InnerCrmBudgetVO budget) {
        BigDecimal total = defaultDecimal(budget.getTotalAmount());
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return "NORMAL";
        }
        BigDecimal used = defaultDecimal(budget.getActualAmount()).add(defaultDecimal(budget.getReservedAmount()));
        BigDecimal ratio = used.divide(total, 4, RoundingMode.HALF_UP);
        if (ratio.compareTo(DEFAULT_BLOCK_THRESHOLD) >= 0) {
            return "BLOCK";
        }
        if (ratio.compareTo(DEFAULT_ALERT_THRESHOLD) >= 0) {
            return "ALERT";
        }
        if (ratio.compareTo(DEFAULT_WARN_THRESHOLD) >= 0) {
            return "WARN";
        }
        return "NORMAL";
    }

    private BigDecimal defaultDecimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
