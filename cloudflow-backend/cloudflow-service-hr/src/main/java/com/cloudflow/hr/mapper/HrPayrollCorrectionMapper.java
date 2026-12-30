package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPayrollCorrection;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrPayrollCorrectionMapper extends BaseMapper<HrPayrollCorrection> {
    boolean hasPendingForEmployeeYear(@Param("tenantId") Long tenantId,
                                     @Param("employeeId") Long employeeId,
                                     @Param("firstMonth") String firstMonth,
                                     @Param("nextYearMonth") String nextYearMonth);

    List<HrPayrollCorrection> selectBySlipIds(@Param("tenantId") Long tenantId,
                                              @Param("slipIds") Collection<Long> slipIds);

    List<HrPayrollCorrection> selectWithCorrectionSlipId(@Param("tenantId") Long tenantId);

    List<HrPayrollCorrection> selectAllActiveOrderCreateDesc(@Param("tenantId") Long tenantId);
}
