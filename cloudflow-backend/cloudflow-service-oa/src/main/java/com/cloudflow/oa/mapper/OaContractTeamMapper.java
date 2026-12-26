package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.OaContract;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaContractTeamMapper {
    record QuoteSource(Long quoteId, Long tenantId, Long customerId, String customerName, Long ownerId, String currency, Integer version) { }
    record OpportunitySource(Long opportunityId, Long tenantId, Long customerId, String stage, String status, Integer version) { }

    List<OaContract> quoteContracts(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
