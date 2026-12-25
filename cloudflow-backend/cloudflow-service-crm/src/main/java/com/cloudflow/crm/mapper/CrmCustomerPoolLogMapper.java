package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.crm.domain.CrmCustomerPoolLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmCustomerPoolLogMapper extends BaseMapper<CrmCustomerPoolLog> {
    Page<CrmCustomerPoolLog> selectLogPage(Page<CrmCustomerPoolLog> page, @Param("tenantId") Long tenantId, @Param("customerId") Long customerId);
}
