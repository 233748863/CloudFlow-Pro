package com.cloudflow.hr.mapper;

import java.math.BigDecimal;
import org.apache.ibatis.annotations.Param;

public interface HrAdvanceApplicationMapper {
    int activeSettlement(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId);
    BigDecimal occupiedAmount(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId, @Param("excludedId") Long excludedId);
}
