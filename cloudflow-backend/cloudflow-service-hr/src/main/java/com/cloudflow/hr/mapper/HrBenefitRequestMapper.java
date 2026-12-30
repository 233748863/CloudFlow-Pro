package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrBenefitRequest;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface HrBenefitRequestMapper extends BaseMapper<HrBenefitRequest> {

    IPage<HrBenefitRequest> selectRequestPage(Page<HrBenefitRequest> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("requestNo") String requestNo,
                                              @Param("employeeId") Long employeeId,
                                              @Param("schemeId") Long schemeId,
                                              @Param("requestType") String requestType,
                                              @Param("status") String status);

    int markPaidAt(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("paidAt") LocalDateTime paidAt,
                   @Param("updateTime") LocalDateTime updateTime);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("status") String status,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIdIfEmpty(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("processInstanceId") String processInstanceId,
                                     @Param("updateTime") LocalDateTime updateTime);
}
