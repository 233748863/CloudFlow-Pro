package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.vo.CrmQuoteVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CrmQuoteMapper extends BaseMapper<CrmQuote> {
    int writeContractLink(@Param("record") CrmQuote record, @Param("expectedVersion") Integer expectedVersion);

    int acceptLinkedContract(@Param("record") CrmQuote record, @Param("expectedVersion") Integer expectedVersion);

    int bindInstanceIdIfBlank(@Param("quoteId") Long quoteId,
                              @Param("instanceId") String instanceId,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);

    List<CrmQuote> selectDueQuotesForExpire(@Param("today") LocalDate today);

    List<CrmQuote> selectAcceptedByOpportunityId(@Param("opportunityId") Long opportunityId);

    CrmQuote lockById(@Param("id") Long id);

    CrmQuote lockAccessible(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("dataScope") DataScope dataScope);

    int writeOwner(@Param("record") CrmQuote record, @Param("expectedVersion") Integer expectedVersion);

    Page<CrmQuote> selectPageByDataScope(Page<CrmQuote> page,
                                         @Param("query") CrmQuote query,
                                         @Param("dataScope") DataScope dataScope);

    Page<CrmQuoteVO> selectVoPageByDataScope(Page<CrmQuoteVO> page,
                                             @Param("query") CrmQuote query,
                                             @Param("dataScope") DataScope dataScope);

    CrmQuote selectByIdWithDataScope(@Param("quoteId") Long quoteId,
                                     @Param("dataScope") DataScope dataScope);

    CrmQuoteVO selectVoByIdWithDataScope(@Param("quoteId") Long quoteId,
                                         @Param("dataScope") DataScope dataScope);

    List<CrmQuote> selectPendingByCustomerIds(@Param("tenantId") Long tenantId,
                                              @Param("customerIds") List<Long> customerIds,
                                              @Param("limit") int limit);

    List<CrmQuote> selectActiveByOwnerId(@Param("tenantId") Long tenantId,
                                         @Param("ownerId") Long ownerId);
}
