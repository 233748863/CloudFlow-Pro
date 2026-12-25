package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmRenewal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface CrmRenewalMapper extends BaseMapper<CrmRenewal> {

    Page<CrmRenewal> selectPageByDataScope(Page<CrmRenewal> page,
                                           @Param("query") CrmRenewal query,
                                           @Param("dataScope") DataScope dataScope);

    CrmRenewal selectByIdWithDataScope(@Param("renewalId") Long renewalId,
                                       @Param("dataScope") DataScope dataScope);

    List<CrmRenewal> selectExpiringByCustomerIds(@Param("tenantId") Long tenantId,
                                                 @Param("customerIds") List<Long> customerIds,
                                                 @Param("startDate") LocalDate startDate,
                                                 @Param("endDate") LocalDate endDate,
                                                 @Param("limit") int limit);
}
