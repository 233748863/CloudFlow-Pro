package com.cloudflow.crm.mapper;

import com.cloudflow.crm.domain.vo.InnerOaCrmQueryModels;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerOaCrmQueryMapper {

    InnerOaCrmQueryModels.CustomerSummaryVO selectCustomerSummary(@Param("tenantId") Long tenantId,
                                                                  @Param("customerId") Long customerId);

    int countActivePortalContact(@Param("req") InnerOaCrmQueryModels.PortalContactVerifyReq req);

    InnerOaCrmQueryModels.OpportunitySourceVO selectOpportunitySource(@Param("tenantId") Long tenantId,
                                                                      @Param("opportunityId") Long opportunityId);

    InnerOaCrmQueryModels.OpportunitySourceVO selectQuoteOpportunity(@Param("tenantId") Long tenantId,
                                                                     @Param("quoteId") Long quoteId);

    InnerOaCrmQueryModels.QuoteSourceVO selectQuoteSource(@Param("tenantId") Long tenantId,
                                                          @Param("quoteId") Long quoteId);

    InnerOaCrmQueryModels.ReceivableVO selectReceivableById(@Param("tenantId") Long tenantId,
                                                            @Param("receivableId") Long receivableId);

    List<Long> selectCurrencyLockedContractIds(@Param("tenantId") Long tenantId,
                                               @Param("contractIds") List<Long> contractIds);

    List<InnerOaCrmQueryModels.ContractReceivableLinkVO> selectReceivablesByContractIds(
            @Param("tenantId") Long tenantId,
            @Param("contractIds") List<Long> contractIds);

    InnerOaCrmQueryModels.DealEventConfirmationVO selectContractDealEventConfirmation(
            @Param("tenantId") Long tenantId,
            @Param("contractId") Long contractId,
            @Param("eventKey") String eventKey);

    List<String> selectExistingDealEventKeys(@Param("tenantId") Long tenantId,
                                             @Param("eventKeys") List<String> eventKeys);

    List<InnerOaCrmQueryModels.DealTeamRowVO> selectDealTeamRows(@Param("tenantId") Long tenantId,
                                                                 @Param("bizType") String bizType,
                                                                 @Param("bizId") Long bizId,
                                                                 @Param("version") Integer version,
                                                                 @Param("currentOnly") boolean currentOnly);

    List<Integer> selectDealTeamVersions(@Param("tenantId") Long tenantId,
                                         @Param("bizType") String bizType,
                                         @Param("bizId") Long bizId);

    boolean hasDealTeamHistory(@Param("tenantId") Long tenantId,
                               @Param("bizType") String bizType,
                               @Param("bizId") Long bizId);

    int insertDealTeam(InnerOaCrmQueryModels.DealTeamRowVO row);

    int retireCurrentDealTeam(@Param("req") InnerOaCrmQueryModels.DealTeamRetireReq req);

    int updateDealTeamPreview(@Param("row") InnerOaCrmQueryModels.DealTeamRowVO row);
}
