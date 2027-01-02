package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.dto.CrmLeadQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CrmLeadMapper extends BaseMapper<CrmLead> {
    CrmLead lockById(@Param("leadId") Long leadId);

    List<CrmLead> selectAllByDataScope(@Param("dataScope") DataScope dataScope);

    CrmLead selectByIdWithDataScope(@Param("leadId") Long leadId,
                                    @Param("dataScope") DataScope dataScope);

    Page<CrmLead> selectPageByDataScope(Page<CrmLead> page,
                                        @Param("query") CrmLeadQueryDTO query,
                                        @Param("dataScope") DataScope dataScope);

    int updateLeadOptimistic(@Param("lead") CrmLead lead,
                             @Param("expectedVersion") Integer expectedVersion);

    int updateLeadQualification(@Param("leadId") Long leadId,
                                @Param("status") String status,
                                @Param("qualifiedBy") Long qualifiedBy,
                                @Param("qualifiedByName") String qualifiedByName,
                                @Param("qualifiedTime") LocalDateTime qualifiedTime,
                                @Param("disqualifyReason") String disqualifyReason,
                                @Param("expectedVersion") Integer expectedVersion,
                                @Param("updateBy") String updateBy,
                                @Param("updateTime") LocalDateTime updateTime);

    int updateLeadUnsubscribe(@Param("leadId") Long leadId,
                              @Param("unsubscribeFlag") Integer unsubscribeFlag,
                              @Param("unsubscribeTime") LocalDateTime unsubscribeTime,
                              @Param("expectedVersion") Integer expectedVersion,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);

    List<CrmLead> selectByCampaignAndCreateTimeRange(@Param("tenantId") Long tenantId,
                                                     @Param("campaignId") Long campaignId,
                                                     @Param("from") LocalDateTime from,
                                                     @Param("endExclusive") LocalDateTime endExclusive);

    long countByCampaignId(@Param("tenantId") Long tenantId,
                           @Param("campaignId") Long campaignId);

    long countByTerritoryId(@Param("tenantId") Long tenantId,
                            @Param("territoryId") Long territoryId);

    int updateLastFollowUpTime(@Param("leadId") Long leadId,
                               @Param("followUpTime") LocalDateTime followUpTime);

    int updateLeadScoreOptimistic(@Param("leadId") Long leadId,
                                  @Param("version") Integer version,
                                  @Param("leadScore") Integer leadScore,
                                  @Param("scoreUpdatedTime") LocalDateTime scoreUpdatedTime,
                                  @Param("updateBy") String updateBy,
                                  @Param("updateTime") LocalDateTime updateTime);

    List<CrmLead> selectOpenByOwnerId(@Param("ownerId") Long ownerId);

    int reassignOwnerBatch(@Param("fromOwnerId") Long fromOwnerId,
                           @Param("toOwnerId") Long toOwnerId,
                           @Param("toOwnerName") String toOwnerName,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int reassignOwnerById(@Param("leadId") Long leadId,
                          @Param("fromOwnerId") Long fromOwnerId,
                          @Param("toOwnerId") Long toOwnerId,
                          @Param("toOwnerName") String toOwnerName,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countByOwnerId(@Param("ownerId") Long ownerId);

    List<CrmLead> selectDuplicateCandidates(@Param("tenantId") Long tenantId,
                                            @Param("nameKeyword") String nameKeyword,
                                            @Param("phone") String phone,
                                            @Param("email") String email,
                                            @Param("excludeId") Long excludeId);
}
