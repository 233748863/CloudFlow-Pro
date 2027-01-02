package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.dto.CrmCustomerQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CrmCustomerMapper extends BaseMapper<CrmCustomer> {
    List<CrmCustomer> selectAllByDataScope(@Param("dataScope") DataScope dataScope);

    Page<CrmCustomer> selectPageByDataScope(Page<CrmCustomer> page,
                                            @Param("query") CrmCustomerQueryDTO query,
                                            @Param("dataScope") DataScope dataScope);

    CrmCustomer selectByIdWithDataScope(@Param("customerId") Long customerId,
                                        @Param("dataScope") DataScope dataScope);

    Page<CrmCustomer> selectPoolPage(Page<CrmCustomer> page,
                                     @Param("tenantId") Long tenantId,
                                     @Param("customerName") String customerName,
                                     @Param("industry") String industry,
                                     @Param("levelCode") String levelCode,
                                     @Param("customerTags") String customerTags);

    int releaseToPoolAtomic(@Param("tenantId") Long tenantId,
                            @Param("customerId") Long customerId,
                            @Param("originalOwnerId") Long originalOwnerId,
                            @Param("originalOwnerName") String originalOwnerName,
                            @Param("updateBy") String updateBy,
                            @Param("now") LocalDateTime now);

    int claimFromPoolAtomic(@Param("tenantId") Long tenantId,
                            @Param("customerId") Long customerId,
                            @Param("ownerId") Long ownerId,
                            @Param("ownerName") String ownerName,
                            @Param("deptId") Long deptId,
                            @Param("deptName") String deptName,
                            @Param("updateBy") String updateBy,
                            @Param("now") LocalDateTime now);

    int assignOwnerAtomic(@Param("tenantId") Long tenantId,
                          @Param("customerId") Long customerId,
                          @Param("ownerId") Long ownerId,
                          @Param("ownerName") String ownerName,
                          @Param("deptId") Long deptId,
                          @Param("deptName") String deptName,
                          @Param("updateBy") String updateBy,
                          @Param("now") LocalDateTime now);

    long countOwnedActiveCustomers(@Param("tenantId") Long tenantId,
                                   @Param("ownerId") Long ownerId);

    List<CrmCustomer> selectAutoReleaseCandidates(@Param("tenantId") Long tenantId,
                                                  @Param("threshold") LocalDateTime threshold,
                                                  @Param("deptId") Long deptId,
                                                  @Param("levelCode") String levelCode,
                                                  @Param("customerTags") String customerTags);

    int updateCustomerOptimistic(@Param("c") CrmCustomer customer);

    List<CrmCustomer> selectStaleFollowByCustomerIds(@Param("tenantId") Long tenantId,
                                                     @Param("customerIds") List<Long> customerIds,
                                                     @Param("threshold") LocalDateTime threshold,
                                                     @Param("limit") int limit);

    List<CrmCustomer> selectFollowUpOverdue(@Param("tenantId") Long tenantId,
                                            @Param("threshold") LocalDateTime threshold);

    long countByTerritoryId(@Param("tenantId") Long tenantId,
                            @Param("territoryId") Long territoryId);

    int updateLevelCode(@Param("customerId") Long customerId,
                        @Param("levelCode") String levelCode,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    int updateLastFollowUpTimeIfLater(@Param("customerId") Long customerId,
                                      @Param("followUpTime") LocalDateTime followUpTime);

    int updateHealthSnapshot(@Param("customerId") Long customerId,
                             @Param("tenantId") Long tenantId,
                             @Param("healthLevel") String healthLevel,
                             @Param("healthReason") String healthReason,
                             @Param("lastFollowUpTime") LocalDateTime lastFollowUpTime,
                             @Param("nextFollowUpTime") LocalDateTime nextFollowUpTime,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    int softDeleteByIdAndTenant(@Param("customerId") Long customerId,
                                @Param("tenantId") Long tenantId,
                                @Param("updateBy") String updateBy,
                                @Param("updateTime") LocalDateTime updateTime);

    CrmCustomer selectByTenantAndCustomerCode(@Param("tenantId") Long tenantId,
                                              @Param("customerCode") String customerCode);

    List<CrmCustomer> selectByOwnerId(@Param("ownerId") Long ownerId);

    int reassignOwnerBatch(@Param("fromOwnerId") Long fromOwnerId,
                           @Param("toOwnerId") Long toOwnerId,
                           @Param("toOwnerName") String toOwnerName,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int reassignOwnerById(@Param("customerId") Long customerId,
                          @Param("fromOwnerId") Long fromOwnerId,
                          @Param("toOwnerId") Long toOwnerId,
                          @Param("toOwnerName") String toOwnerName,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countByOwnerId(@Param("ownerId") Long ownerId);

    List<CrmCustomer> selectDuplicateCandidates(@Param("tenantId") Long tenantId,
                                                @Param("nameKeyword") String nameKeyword,
                                                @Param("phone") String phone,
                                                @Param("email") String email,
                                                @Param("creditCode") String creditCode,
                                                @Param("excludeId") Long excludeId);

    List<Long> selectActiveCustomerIdsForHealthRefresh(@Param("tenantId") Long tenantId,
                                                       @Param("limit") int limit);
}
