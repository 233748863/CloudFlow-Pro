package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaContract;
import com.cloudflow.oa.domain.OaSealApplication;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 合同台账 Mapper。
 */
@Mapper
public interface OaContractMapper extends BaseMapper<OaContract> {

    Page<OaContract> selectPageByDataScope(Page<OaContract> page,
                                           @Param("query") OaContract query,
                                           @Param("dataScope") DataScope dataScope);
    List<Long> selectOutboxLockedContractIds(@Param("tenantId") Long tenantId, @Param("contractIds") List<Long> contractIds);
    List<Long> selectWriteoffBusinessIds(@Param("tenantId") Long tenantId, @Param("businessIds") List<Long> businessIds);
    OaContract selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);
    OaContract selectTeamForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("dataScope") DataScope dataScope);
    int writeTeamOwner(@Param("contract") OaContract contract, @Param("expectedVersion") Integer expectedVersion);
    int removeLocked(@Param("contract") OaContract contract);

    long countByContractNoPrefix(@Param("prefix") String prefix);

    int bindInstance(@Param("contractId") Long contractId,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    List<OaContract> selectFulfilmentTrackedContracts(@Param("tenantId") Long tenantId,
                                                      @Param("statuses") Collection<String> statuses);

    List<OaContract> selectExpiringContracts(@Param("startDate") LocalDate startDate,
                                             @Param("endDate") LocalDate endDate,
                                             @Param("statuses") Collection<String> statuses);

    List<OaContract> selectHighAmountMissingAttachment(@Param("threshold") BigDecimal threshold);

    List<OaSealApplication> selectOverdueContractSealApplications(@Param("statuses") Collection<String> statuses,
                                                                  @Param("now") LocalDateTime now);

    List<OaContract> selectSealedUnarchived(@Param("status") String status);

    List<OaContract> selectOriginsByIds(@Param("tenantId") Long tenantId,
                                        @Param("contractIds") Collection<Long> contractIds);

    int updateInvoiceStatus(@Param("contractId") Long contractId,
                            @Param("invoiceStatus") String invoiceStatus,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    List<OaContract> selectByStatusUpdatedBefore(@Param("status") String status,
                                                 @Param("threshold") LocalDateTime threshold);
}
