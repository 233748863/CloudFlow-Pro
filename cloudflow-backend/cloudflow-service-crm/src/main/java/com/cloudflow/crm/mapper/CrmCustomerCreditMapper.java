package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmCustomerCredit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Mapper
public interface CrmCustomerCreditMapper extends BaseMapper<CrmCustomerCredit> {
    Long lockCustomer(@Param("customerId") Long customerId);
    CrmCustomerCredit lockByCustomer(@Param("customerId") Long customerId);
    CrmCustomerCredit selectByCustomerId(@Param("customerId") Long customerId);
    int bindInstanceIdOptimistic(@Param("creditId") Long creditId,
                                 @Param("version") Integer version,
                                 @Param("instanceId") String instanceId,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);
    int applyApprovedCreditOptimistic(@Param("creditId") Long creditId,
                                      @Param("version") Integer version,
                                      @Param("proposed") CrmCustomerCredit proposed,
                                      @Param("instanceId") String instanceId,
                                      @Param("updateBy") String updateBy,
                                      @Param("updateTime") LocalDateTime updateTime);
    int updateBypassOptimistic(@Param("creditId") Long creditId,
                               @Param("version") Integer version,
                               @Param("bypassFlag") Integer bypassFlag,
                               @Param("bypassReason") String bypassReason,
                               @Param("bypassBy") Long bypassBy,
                               @Param("bypassTime") LocalDateTime bypassTime,
                               @Param("bypassExpireDate") LocalDate bypassExpireDate,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);
    Map<String, BigDecimal> exposure(@Param("customerId") Long customerId, @Param("today") LocalDate today);
}
