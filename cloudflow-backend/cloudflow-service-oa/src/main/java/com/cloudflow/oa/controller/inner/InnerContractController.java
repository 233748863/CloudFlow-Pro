package com.cloudflow.oa.controller.inner;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.oa.domain.OaContract;
import com.cloudflow.oa.domain.dto.OaContractTeamRequest;
import com.cloudflow.oa.domain.vo.ContractVO;
import com.cloudflow.oa.domain.vo.OaContractTeamView;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.service.IOaContractService;
import com.cloudflow.oa.service.impl.OaContractTeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * OA 内部合同接口（供 CRM 服务调用：合同草稿/来源/列表/销售分成团队）
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/inner/oa")
public class InnerContractController {

    private final OaContractMapper mapper;
    private final IOaContractService contracts;
    private final OaContractTeamService teams;

    public record Origin(Long contractId, Long customerId, String sourceType, Long sourceId, String currency, String status) { }

    public record Summary(Long contractId, String contractNo, String contractName, Long customerId, String customerName,
            String counterpartyName, String status, String riskLevel, BigDecimal amount, String invoiceStatus,
            Long projectId, String projectName) { }

    @Data
    public static class Draft {
        @NotBlank
        private String contractName;
        @NotBlank
        private String counterpartyName;
        @NotBlank
        private String contractType;
        @NotNull
        private BigDecimal amount;
        private String currency;
        private Long ownerId;
        private String ownerName;
        private Long deptId;
        private String deptName;
        @NotNull
        @Positive
        private Long customerId;
        private String customerName;
        private String remark;
        @NotBlank
        @Pattern(regexp = "CRM_CUSTOMER|CRM_QUOTE|CRM_OPPORTUNITY|CRM_RENEWAL")
        private String sourceType;
        @NotNull
        @Positive
        private Long sourceId;
        private Integer sourceVersion;
        private Integer opportunityVersion;
        private List<DraftLine> lines;
    }

    @Data
    public static class DraftLine {
        private String productNo;
        private String productName;
        private String spec;
        private String unit;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal discountRate;
        private BigDecimal lineAmount;
    }

    @PostMapping("/crm-contracts/draft")
    @RepeatSubmit
    @SysLog("CRM生成合同草稿")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Long> createDraft(@Valid @RequestBody Draft request) {
        if (UserContext.getUserId() == null) {
            return R.fail(403, "生成CRM合同草稿需要用户身份");
        }
        OaContract contract = new OaContract();
        BeanUtils.copyProperties(request, contract);
        if (request.getLines() != null && !request.getLines().isEmpty()) {
            String baseRemark = contract.getRemark() == null ? "" : contract.getRemark().trim();
            if (!baseRemark.contains("【产品明细】")) {
                StringBuilder summary = new StringBuilder(baseRemark);
                if (!summary.isEmpty()) {
                    summary.append("\n");
                }
                summary.append("【产品明细】");
                int idx = 1;
                for (DraftLine line : request.getLines()) {
                    if (line == null || line.getProductName() == null) {
                        continue;
                    }
                    if (idx > 1) {
                        summary.append("；");
                    }
                    summary.append(idx++).append(".")
                            .append(line.getProductName());
                    if (line.getSpec() != null && !line.getSpec().isBlank()) {
                        summary.append("(").append(line.getSpec()).append(")");
                    }
                    if (line.getQuantity() != null) {
                        summary.append(" x ").append(line.getQuantity().stripTrailingZeros().toPlainString());
                        if (line.getUnit() != null && !line.getUnit().isBlank()) {
                            summary.append(line.getUnit());
                        }
                    }
                    if (line.getLineAmount() != null) {
                        summary.append(" = ").append(line.getLineAmount().toPlainString());
                    }
                }
                String fullRemark = summary.toString();
                contract.setRemark(fullRemark.length() > 1900 ? fullRemark.substring(0, 1900) : fullRemark);
            }
        }
        try {
            return R.ok(contracts.createContract(contract, request.getSourceVersion(), request.getOpportunityVersion()));
        } catch (IllegalArgumentException exception) {
            return R.fail(exception.getMessage());
        }
    }

    @GetMapping("/crm-contracts/{id}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Summary> detail(@PathVariable Long id) {
        if (UserContext.getUserId() == null) {
            return R.fail(403, "读取CRM合同需要用户身份");
        }
        OaContract query = new OaContract();
        query.setContractId(id);
        PageQuery page = new PageQuery();
        page.setPageSize(1);
        List<ContractVO> records = contracts.queryPage(query, page).getItems();
        return records.isEmpty() ? R.fail("合同不存在或无权访问") : R.ok(toSummary(records.get(0)));
    }

    @GetMapping("/crm-contracts/list")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<PageResult<Summary>> list(@RequestParam Long customerId,
            @RequestParam(required = false) String status, PageQuery page) {
        if (UserContext.getUserId() == null) {
            return R.fail(403, "读取CRM合同需要用户身份");
        }
        OaContract query = new OaContract();
        query.setCustomerId(customerId);
        query.setStatus(status);
        PageResult<ContractVO> records = contracts.queryPage(query, page);
        return R.ok(new PageResult<>(records.getItems().stream().map(this::toSummary).toList(),
                records.getTotal(), records.getPageNum(), records.getPageSize()));
    }

    @PostMapping("/crm-contracts/origins")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<Origin>> origins(@RequestBody List<Long> contractIds) {
        Long tenantId = TenantContext.getTenantId() == null ? UserContext.getTenantId() : TenantContext.getTenantId();
        if (tenantId == null || contractIds == null || contractIds.isEmpty() || contractIds.size() > 500) {
            throw new IllegalArgumentException("租户不能为空且每次查询1至500份合同");
        }
        List<OaContract> rows = mapper.selectOriginsByIds(tenantId, contractIds);
        return R.ok(rows.stream()
                .map(contract -> new Origin(contract.getContractId(), contract.getCustomerId(),
                        contract.getSourceType(), contract.getSourceId(), contract.getCurrency(), contract.getStatus()))
                .toList());
    }

    @GetMapping("/contract-teams/{id}")
    @Inner(allowedServices = "cloudflow-service-crm")
    @SaCheckPermission({"crm:deal-team:query", "oa:contract:list"})
    public R<OaContractTeamView> readTeam(@PathVariable Long id, @RequestParam(required = false) Integer teamVersion) {
        try {
            return R.ok(teams.read(id, teamVersion));
        } catch (IllegalArgumentException rejected) {
            return R.fail(rejected.getMessage());
        }
    }

    @PutMapping("/contract-teams/{id}")
    @Inner(allowedServices = "cloudflow-service-crm")
    @SaCheckPermission({"crm:deal-team:manage", "oa:contract:list"})
    @RepeatSubmit
    @SysLog("维护合同销售分成团队")
    public R<OaContractTeamView> updateTeam(@PathVariable Long id, @RequestBody OaContractTeamRequest request) {
        try {
            return R.ok(teams.save(id, request));
        } catch (IllegalArgumentException rejected) {
            return R.fail(rejected.getMessage());
        }
    }

    private Summary toSummary(ContractVO contract) {
        return new Summary(contract.getContractId(), contract.getContractNo(), contract.getContractName(),
                contract.getCustomerId(), contract.getCustomerName(), contract.getCounterpartyName(),
                contract.getStatus(), contract.getRiskLevel(), contract.getAmount(), contract.getInvoiceStatus(),
                contract.getProjectId(), contract.getProjectName());
    }
}
