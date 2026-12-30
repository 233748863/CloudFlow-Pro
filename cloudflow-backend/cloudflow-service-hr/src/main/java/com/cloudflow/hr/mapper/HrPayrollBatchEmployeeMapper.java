package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPayrollBatchEmployee;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrPayrollBatchEmployeeMapper extends BaseMapper<HrPayrollBatchEmployee> {

    int deleteByBatchId(@Param("tenantId") Long tenantId,
                        @Param("batchId") Long batchId);

    List<HrPayrollBatchEmployee> selectByBatchIds(@Param("tenantId") Long tenantId,
                                                  @Param("batchIds") Collection<Long> batchIds);

    List<HrPayrollBatchEmployee> selectByBatchIdOrderEmployeeAsc(@Param("tenantId") Long tenantId,
                                                                 @Param("batchId") Long batchId);
}
