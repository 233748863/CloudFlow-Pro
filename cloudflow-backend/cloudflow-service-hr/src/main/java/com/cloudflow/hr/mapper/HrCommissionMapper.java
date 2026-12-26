package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface HrCommissionMapper {
    HrPayrollPeriod lockPeriod(@Param("tenantId") Long tenantId, @Param("periodId") Long periodId);
}
