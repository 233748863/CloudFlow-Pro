package com.cloudflow.crm.service;

import com.cloudflow.crm.domain.dto.customer.CrmCustomerCreateDTO;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerDrawerVO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerPageVO;

/**
 * CRM 客户高密度列表与 360 详情抽屉纯只读聚合服务
 */
public interface CrmCustomerViewService {

    CrmCustomerPageVO queryCustomerPage(CrmCustomerQueryDTO query);

    CrmCustomerDrawerVO getCustomerDrawer(Long customerId);

    Long createCustomer(CrmCustomerCreateDTO dto);
}
