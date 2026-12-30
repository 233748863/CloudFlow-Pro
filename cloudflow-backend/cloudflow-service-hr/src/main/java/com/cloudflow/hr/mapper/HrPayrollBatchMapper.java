package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrPayrollBatchMapper extends BaseMapper<HrPayrollBatch> {

    long countCalculatingByPeriod(@Param("tenantId") Long tenantId,
                                  @Param("payrollPeriodId") Long payrollPeriodId);

    long countActiveByPeriod(@Param("tenantId") Long tenantId,
                             @Param("payrollPeriodId") Long payrollPeriodId);

    long countUnfinishedByPeriod(@Param("tenantId") Long tenantId,
                                 @Param("payrollPeriodId") Long payrollPeriodId);

    List<HrPayrollBatch> selectAllActiveOrderCreateDesc(@Param("tenantId") Long tenantId);

    List<HrPayrollBatch> selectByBatchIds(@Param("tenantId") Long tenantId,
                                          @Param("batchIds") Collection<Long> batchIds);
}
