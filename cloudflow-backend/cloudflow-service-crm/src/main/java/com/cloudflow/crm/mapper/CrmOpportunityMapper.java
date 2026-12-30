package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmOpportunity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Mapper
public interface CrmOpportunityMapper extends BaseMapper<CrmOpportunity> {
    CrmOpportunity lockById(@Param("id") Long id);
    CrmOpportunity lockAccessible(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("dataScope") DataScope dataScope);
    int writeOpportunity(@Param("record") CrmOpportunity record, @Param("expectedVersion") Integer expectedVersion);
    int initializeTeam(@Param("record") CrmOpportunity record);
    int writeTeam(@Param("record") CrmOpportunity record, @Param("expectedVersion") Integer expectedVersion);

    Page<CrmOpportunity> selectPageByDataScope(Page<CrmOpportunity> page,
                                               @Param("query") CrmOpportunity query,
                                               @Param("dataScope") DataScope dataScope);

    CrmOpportunity selectByIdWithDataScope(@Param("opportunityId") Long opportunityId,
                                           @Param("dataScope") DataScope dataScope);

    long countByCampaignId(@Param("tenantId") Long tenantId,
                           @Param("campaignId") Long campaignId);

    List<CrmOpportunity> selectStalledByCustomerIds(@Param("tenantId") Long tenantId,
                                                    @Param("customerIds") List<Long> customerIds,
                                                    @Param("threshold") LocalDateTime threshold,
                                                    @Param("limit") int limit);

    List<CrmOpportunity> selectBoardByCustomerIds(@Param("tenantId") Long tenantId,
                                                  @Param("customerIds") List<Long> customerIds);

    List<CrmOpportunity> selectOpenByOwnerId(@Param("tenantId") Long tenantId,
                                             @Param("ownerId") Long ownerId);

    List<CrmOpportunity> selectStalledOpenByFollowUp(@Param("tenantId") Long tenantId,
                                                     @Param("threshold") LocalDateTime threshold);

    int updateLatestFollowUpTimeIfLater(@Param("opportunityId") Long opportunityId,
                                        @Param("followUpTime") LocalDateTime followUpTime);

    List<CrmOpportunity> selectByCampaignAndCustomerIds(@Param("campaignId") Long campaignId,
                                                        @Param("customerIds") Collection<Long> customerIds);

    long countByCustomerIdAndStage(@Param("customerId") Long customerId,
                                   @Param("stage") String stage);

    long countActiveByCustomerId(@Param("customerId") Long customerId);

    List<CrmOpportunity> selectByCustomerIdOrderByUpdateDesc(@Param("customerId") Long customerId);

    long countByOwnerId(@Param("ownerId") Long ownerId);
}
