package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import org.apache.ibatis.annotations.Param;

public interface HrPayrollBatchMapper extends BaseMapper<HrPayrollBatch> {

    long countCalculatingByPeriod(@Param("tenantId") Long tenantId,
                                  @Param("payrollPeriodId") Long payrollPeriodId);

    long countActiveByPeriod(@Param("tenantId") Long tenantId,
                             @Param("payrollPeriodId") Long payrollPeriodId);

    long countUnfinishedByPeriod(@Param("tenantId") Long tenantId,
                                 @Param("payrollPeriodId") Long payrollPeriodId);
}
