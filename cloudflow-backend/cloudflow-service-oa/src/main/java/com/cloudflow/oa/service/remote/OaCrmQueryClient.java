package com.cloudflow.oa.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-service-crm", path = "/inner/crm/oa-query", contextId = "oaCrmQueryClient")
public interface OaCrmQueryClient {

    @GetMapping("/customers/{customerId}")
    R<OaRemoteModels.CustomerSummaryVO> getCustomerSummary(@PathVariable("customerId") Long customerId,
                                                           @RequestParam("tenantId") Long tenantId);

    @PostMapping("/portal/verify-contact")
    R<Boolean> verifyPortalContact(@RequestBody OaRemoteModels.PortalContactVerifyReq req);

    @GetMapping("/opportunities/{opportunityId}")
    R<OaRemoteModels.OpportunitySourceVO> getOpportunitySource(@PathVariable("opportunityId") Long opportunityId,
                                                               @RequestParam("tenantId") Long tenantId);

    @GetMapping("/quotes/{quoteId}/opportunity")
    R<OaRemoteModels.OpportunitySourceVO> getQuoteOpportunity(@PathVariable("quoteId") Long quoteId,
                                                              @RequestParam("tenantId") Long tenantId);

    @GetMapping("/quotes/{quoteId}")
    R<OaRemoteModels.QuoteSourceVO> getQuoteSource(@PathVariable("quoteId") Long quoteId,
                                                   @RequestParam("tenantId") Long tenantId);

    @GetMapping("/receivables/{receivableId}")
    R<OaRemoteModels.ReceivableVO> getReceivable(@PathVariable("receivableId") Long receivableId,
                                                 @RequestParam("tenantId") Long tenantId);

    @PostMapping("/contracts/currency-locks")
    R<OaRemoteModels.ContractCurrencyLockVO> getContractCurrencyLocks(
            @RequestBody OaRemoteModels.ContractCurrencyLockReq req);

    @GetMapping("/deal-events/confirmation")
    R<OaRemoteModels.DealEventConfirmationVO> getContractDealEventConfirmation(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("contractId") Long contractId,
            @RequestParam("eventKey") String eventKey);

    @PostMapping("/deal-events/existing-keys")
    R<List<String>> listExistingDealEventKeys(@RequestBody OaRemoteModels.EventKeysReq req);

    @GetMapping("/deal-teams/rows")
    R<List<OaRemoteModels.DealTeamRowVO>> listDealTeamRows(@RequestParam("tenantId") Long tenantId,
                                                           @RequestParam("bizType") String bizType,
                                                           @RequestParam("bizId") Long bizId,
                                                           @RequestParam(value = "version", required = false) Integer version,
                                                           @RequestParam("currentOnly") boolean currentOnly);

    @GetMapping("/deal-teams/versions")
    R<List<Integer>> listDealTeamVersions(@RequestParam("tenantId") Long tenantId,
                                          @RequestParam("bizType") String bizType,
                                          @RequestParam("bizId") Long bizId);

    @GetMapping("/deal-teams/has-history")
    R<Boolean> hasDealTeamHistory(@RequestParam("tenantId") Long tenantId,
                                  @RequestParam("bizType") String bizType,
                                  @RequestParam("bizId") Long bizId);

    @PostMapping("/deal-teams/insert")
    R<Long> insertDealTeam(@RequestBody OaRemoteModels.DealTeamRowVO row);

    @PostMapping("/deal-teams/retire-current")
    R<Integer> retireCurrentDealTeam(@RequestBody OaRemoteModels.DealTeamRetireReq req);

    @PostMapping("/deal-teams/update-preview")
    R<Integer> updateDealTeamPreview(@RequestBody OaRemoteModels.DealTeamRowVO row);
}
