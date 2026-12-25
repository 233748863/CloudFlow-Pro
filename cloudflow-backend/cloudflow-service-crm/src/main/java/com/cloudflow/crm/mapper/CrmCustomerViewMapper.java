package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerDrawerVO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerListItemVO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerPageVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * CRM 客户列表与 360 详情抽屉 100% XML 纯只读聚合 Mapper（严禁跨库访问非 crm_* 表）
 */
@Mapper
public interface CrmCustomerViewMapper {

    Page<CrmCustomerListItemVO> selectCustomerPage(Page<CrmCustomerListItemVO> page,
                                                   @Param("tenantId") Long tenantId,
                                                   @Param("userId") Long userId,
                                                   @Param("query") CrmCustomerQueryDTO query);

    CrmCustomerPageVO.FilterCounts selectFilterCounts(@Param("tenantId") Long tenantId,
                                                      @Param("userId") Long userId);

    List<CrmCustomerPageVO.TerritoryOption> selectTerritoryOptions(@Param("tenantId") Long tenantId);

    CrmCustomerDrawerVO.Overview selectCustomerOverview(@Param("tenantId") Long tenantId,
                                                        @Param("customerId") Long customerId);

    List<CrmCustomerDrawerVO.ContactItem> selectContacts(@Param("tenantId") Long tenantId,
                                                         @Param("customerId") Long customerId);

    List<CrmCustomerDrawerVO.ActivityItem> selectActivities(@Param("tenantId") Long tenantId,
                                                            @Param("customerId") Long customerId,
                                                            @Param("limit") int limit);

    List<CrmCustomerDrawerVO.OpportunityItem> selectOpportunities(@Param("tenantId") Long tenantId,
                                                                  @Param("customerId") Long customerId);

    List<CrmCustomerDrawerVO.QuoteItem> selectQuotes(@Param("tenantId") Long tenantId,
                                                     @Param("customerId") Long customerId);

    List<CrmCustomerDrawerVO.ReceivableItem> selectReceivables(@Param("tenantId") Long tenantId,
                                                               @Param("customerId") Long customerId);

    CrmCustomerDrawerVO.CreditInfo selectCreditInfo(@Param("tenantId") Long tenantId,
                                                    @Param("customerId") Long customerId);
}
