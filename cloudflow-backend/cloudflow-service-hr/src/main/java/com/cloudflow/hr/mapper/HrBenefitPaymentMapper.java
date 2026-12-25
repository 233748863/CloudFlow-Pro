package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrBenefitPayment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrBenefitPaymentMapper extends BaseMapper<HrBenefitPayment> {

    List<HrBenefitPayment> selectListByCondition(@Param("tenantId") Long tenantId,
                                                 @Param("employeeId") Long employeeId,
                                                 @Param("periodMonth") String periodMonth,
                                                 @Param("status") String status);

    List<HrBenefitPayment> selectByEmployeeAndPeriodRange(@Param("tenantId") Long tenantId,
                                                          @Param("employeeId") Long employeeId,
                                                          @Param("startMonth") String startMonth,
                                                          @Param("endMonth") String endMonth);

    long countByEmployeeSchemeMonth(@Param("tenantId") Long tenantId,
                                    @Param("employeeId") Long employeeId,
                                    @Param("schemeId") Long schemeId,
                                    @Param("periodMonth") String periodMonth);
}
