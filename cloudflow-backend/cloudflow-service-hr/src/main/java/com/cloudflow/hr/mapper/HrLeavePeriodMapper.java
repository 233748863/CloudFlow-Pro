package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeavePeriod;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrLeavePeriodMapper extends BaseMapper<HrLeavePeriod> {

    HrLeavePeriod selectLocked(@Param("periodId") Long periodId,
                               @Param("tenantId") Long tenantId);

    List<HrLeavePeriod> selectOpenForDate(@Param("tenantId") Long tenantId,
                                          @Param("targetDate") LocalDate targetDate);

    List<HrLeavePeriod> selectUnclosedEndingBefore(@Param("tenantId") Long tenantId,
                                                   @Param("beforeDate") LocalDate beforeDate);

    long countOverlappingExcluding(@Param("tenantId") Long tenantId,
                                   @Param("excludePeriodId") Long excludePeriodId,
                                   @Param("startDate") LocalDate startDate,
                                   @Param("endDate") LocalDate endDate);

    List<HrLeavePeriod> selectOpenEndingBefore(@Param("tenantId") Long tenantId,
                                               @Param("beforeDate") LocalDate beforeDate);

    List<HrLeavePeriod> selectOpenStartingOn(@Param("tenantId") Long tenantId,
                                             @Param("startDate") LocalDate startDate);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("periodId") Long periodId,
                     @Param("status") String status);

    List<HrLeavePeriod> selectPeriodList(@Param("tenantId") Long tenantId,
                                         @Param("status") String status);

    int clearDefaultFlag(@Param("tenantId") Long tenantId);

    HrLeavePeriod selectActiveById(@Param("tenantId") Long tenantId,
                                   @Param("periodId") Long periodId);
}
