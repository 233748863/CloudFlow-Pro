package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrPayrollPeriodMapper extends BaseMapper<HrPayrollPeriod> {

    List<HrPayrollPeriod> selectPeriodList(@Param("tenantId") Long tenantId,
                                           @Param("status") String status,
                                           @Param("frequency") String frequency);

    List<HrPayrollPeriod> selectOverlapping(@Param("tenantId") Long tenantId,
                                            @Param("startDate") LocalDate startDate,
                                            @Param("endDate") LocalDate endDate);

    List<HrPayrollPeriod> selectOpenStartingAfter(@Param("tenantId") Long tenantId,
                                                  @Param("afterDate") LocalDate afterDate);

    long countOverlappingExcluding(@Param("tenantId") Long tenantId,
                                   @Param("excludePeriodId") Long excludePeriodId,
                                   @Param("startDate") LocalDate startDate,
                                   @Param("endDate") LocalDate endDate);
}
