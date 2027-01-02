package com.cloudflow.oa.controller.inner;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.oauth2.OAuthFailure;
import com.cloudflow.common.security.oauth2.OAuthIdentity;
import com.cloudflow.common.security.oauth2.OAuthResourceContext;
import com.cloudflow.common.security.oauth2.OAuthResources;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizExpenseItem;
import com.cloudflow.oa.domain.OaContract;
import com.cloudflow.oa.domain.vo.ContractVO;
import com.cloudflow.oa.service.IExpenseClaimService;
import com.cloudflow.oa.service.IOaContractService;
import com.cloudflow.oa.service.remote.OaOAuthVerificationClient;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * OA 开放平台 OAuth2 受限读写资源内部控制器（仅允许 cloudflow-auth 调用）。
 */
@RestController
@RequestMapping("/inner/oa/oauth2")
@RequiredArgsConstructor
public class OaOAuthResourceController {

    private final OaOAuthVerificationClient verifier;
    private final IOaContractService contractService;
    private final IExpenseClaimService expenseClaimService;

    @PostMapping("/contracts/query")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方查询OA合同摘要", logParams = false)
    public R<PageResult<OAuthResources.ContractSummary>> queryContracts(@RequestBody OAuthResources.ContractQuery request) {
        if (request == null || request.pageNum() < 1 || request.pageSize() < 1 || request.pageSize() > 100) {
            throw OAuthFailure.invalid("合同分页参数不合法");
        }
        OAuthIdentity identity = verifyToken(request.tokenHash());
        return OAuthResourceContext.read(identity, "oa.contract.read", () -> {
            OaContract filter = new OaContract();
            if (request.keyword() != null && !request.keyword().isBlank()) {
                filter.setContractName(request.keyword().trim());
            }
            if (request.status() != null && !request.status().isBlank()) {
                filter.setStatus(request.status().trim());
            }
            PageQuery pq = new PageQuery();
            pq.setPageNum(request.pageNum());
            pq.setPageSize(request.pageSize());
            PageResult<ContractVO> page = contractService.queryPage(filter, pq);
            List<OAuthResources.ContractSummary> rows = page.getItems() == null ? List.of() : page.getItems().stream()
                    .map(c -> new OAuthResources.ContractSummary(
                            c.getContractId(), c.getContractNo(), c.getContractName(),
                            c.getCounterpartyName(), c.getAmount(), c.getCurrency(),
                            c.getStatus(), c.getSignedFlag()))
                    .toList();
            return R.ok(new PageResult<>(rows, page.getTotal(), page.getPageNum(), page.getPageSize()));
        });
    }

    @PostMapping("/expenses/create")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方推送OA报销草稿单", logParams = false)
    public R<OAuthResources.CreatedResource> createExpense(@RequestBody OAuthResources.ExpenseCreateRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()
                || request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw OAuthFailure.invalid("报销标题与正数金额不能为空");
        }
        OAuthIdentity identity = verifyToken(request.tokenHash());
        return OAuthResourceContext.read(identity, "oa.expense.write", () -> {
            BizExpenseClaim claim = new BizExpenseClaim();
            claim.setUserId(identity.userId());
            claim.setUserName("oauth2:" + identity.userId());
            claim.setDeptId(identity.deptId());
            claim.setCategory(request.expenseType() == null || request.expenseType().isBlank()
                    ? "OTHER" : request.expenseType().trim().toUpperCase());
            claim.setTotalAmount(request.amount());
            claim.setDescription(request.title().trim()
                    + (request.remark() == null || request.remark().isBlank() ? "" : " - " + request.remark().trim()));
            claim.setStatus("DRAFT");

            BizExpenseItem item = new BizExpenseItem();
            item.setExpenseType(claim.getCategory());
            item.setExpenseDate(LocalDate.now());
            item.setAmount(request.amount());
            item.setDescription(request.title().trim());

            expenseClaimService.createClaim(claim, List.of(item));
            return R.ok(new OAuthResources.CreatedResource(claim.getId(), claim.getClaimNo(), claim.getStatus()));
        });
    }

    private OAuthIdentity verifyToken(String tokenHash) {
        R<OAuthIdentity> result = verifier.verify(new OAuthResources.Verification(tokenHash));
        if (result == null || !result.isSuccess() || result.getData() == null
                || !tokenHash.equals(result.getData().tokenHash())) {
            throw OAuthFailure.unauthenticated();
        }
        return result.getData();
    }
}
