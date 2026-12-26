package com.cloudflow.crm.controller.inner;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.crm.domain.vo.InnerOaCrmQueryModels;
import com.cloudflow.crm.mapper.InnerOaCrmQueryMapper;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * CRM 内部查询与归属团队维护接口，供 OA 合同/发票/门户服务调用，消除 OA 跨库直查 crm_* 表。
 */
@RestController
@RequestMapping("/inner/crm/oa-query")
@RequiredArgsConstructor
public class InnerOaCrmQueryController {

    private static final String ALLOWED_CALLERS =
            "${cloudflow.security.inner.crm.oa-query-callers:cloudflow-service-oa}";

    private final InnerOaCrmQueryMapper queryMapper;

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/customers/{customerId}")
    public R<InnerOaCrmQueryModels.CustomerSummaryVO> getCustomerSummary(
            @PathVariable("customerId") Long customerId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectCustomerSummary(resolvedTenant, customerId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/portal/verify-contact")
    public R<Boolean> verifyPortalContact(@RequestBody InnerOaCrmQueryModels.PortalContactVerifyReq req) {
        if (req == null || req.getCustomerId() == null || req.getContactId() == null || req.getContactVersion() == null) {
            return R.ok(Boolean.FALSE);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(queryMapper.countActivePortalContact(req) > 0);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/opportunities/{opportunityId}")
    public R<InnerOaCrmQueryModels.OpportunitySourceVO> getOpportunitySource(
            @PathVariable("opportunityId") Long opportunityId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectOpportunitySource(resolvedTenant, opportunityId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/quotes/{quoteId}/opportunity")
    public R<InnerOaCrmQueryModels.OpportunitySourceVO> getQuoteOpportunity(
            @PathVariable("quoteId") Long quoteId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectQuoteOpportunity(resolvedTenant, quoteId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/quotes/{quoteId}")
    public R<InnerOaCrmQueryModels.QuoteSourceVO> getQuoteSource(
            @PathVariable("quoteId") Long quoteId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectQuoteSource(resolvedTenant, quoteId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/receivables/{receivableId}")
    public R<InnerOaCrmQueryModels.ReceivableVO> getReceivable(
            @PathVariable("receivableId") Long receivableId,
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectReceivableById(resolvedTenant, receivableId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/contracts/currency-locks")
    public R<InnerOaCrmQueryModels.ContractCurrencyLockVO> getContractCurrencyLocks(
            @RequestBody InnerOaCrmQueryModels.ContractCurrencyLockReq req) {
        InnerOaCrmQueryModels.ContractCurrencyLockVO result = new InnerOaCrmQueryModels.ContractCurrencyLockVO();
        if (req == null || req.getContractIds() == null || req.getContractIds().isEmpty()) {
            result.setLockedContractIds(Collections.emptyList());
            result.setReceivables(Collections.emptyList());
            return R.ok(result);
        }
        Long resolvedTenant = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        result.setLockedContractIds(queryMapper.selectCurrencyLockedContractIds(resolvedTenant, req.getContractIds()));
        result.setReceivables(queryMapper.selectReceivablesByContractIds(resolvedTenant, req.getContractIds()));
        return R.ok(result);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/deal-events/confirmation")
    public R<InnerOaCrmQueryModels.DealEventConfirmationVO> getContractDealEventConfirmation(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam("contractId") Long contractId,
            @RequestParam("eventKey") String eventKey) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectContractDealEventConfirmation(resolvedTenant, contractId, eventKey));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/deal-events/existing-keys")
    public R<List<String>> listExistingDealEventKeys(@RequestBody InnerOaCrmQueryModels.EventKeysReq req) {
        if (req == null || req.getEventKeys() == null || req.getEventKeys().isEmpty()) {
            return R.ok(Collections.emptyList());
        }
        Long resolvedTenant = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        return R.ok(queryMapper.selectExistingDealEventKeys(resolvedTenant, req.getEventKeys()));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/deal-teams/rows")
    public R<List<InnerOaCrmQueryModels.DealTeamRowVO>> listDealTeamRows(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam("bizType") String bizType,
            @RequestParam("bizId") Long bizId,
            @RequestParam(value = "version", required = false) Integer version,
            @RequestParam(value = "currentOnly", defaultValue = "false") boolean currentOnly) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectDealTeamRows(resolvedTenant, bizType, bizId, version, currentOnly));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/deal-teams/versions")
    public R<List<Integer>> listDealTeamVersions(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                 @RequestParam("bizType") String bizType,
                                                 @RequestParam("bizId") Long bizId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectDealTeamVersions(resolvedTenant, bizType, bizId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/deal-teams/has-history")
    public R<Boolean> hasDealTeamHistory(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                         @RequestParam("bizType") String bizType,
                                         @RequestParam("bizId") Long bizId) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.hasDealTeamHistory(resolvedTenant, bizType, bizId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/deal-teams/insert")
    public R<Long> insertDealTeam(@RequestBody InnerOaCrmQueryModels.DealTeamRowVO row) {
        if (row.getTenantId() == null) {
            row.setTenantId(UserContext.getTenantId());
        }
        queryMapper.insertDealTeam(row);
        return R.ok(row.getTeamId());
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/deal-teams/retire-current")
    public R<Integer> retireCurrentDealTeam(@RequestBody InnerOaCrmQueryModels.DealTeamRetireReq req) {
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(queryMapper.retireCurrentDealTeam(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/deal-teams/update-preview")
    public R<Integer> updateDealTeamPreview(@RequestBody InnerOaCrmQueryModels.DealTeamRowVO row) {
        if (row.getTenantId() == null) {
            row.setTenantId(UserContext.getTenantId());
        }
        return R.ok(queryMapper.updateDealTeamPreview(row));
    }
}
