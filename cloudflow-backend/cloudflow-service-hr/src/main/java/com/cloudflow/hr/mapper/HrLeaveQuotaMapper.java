package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeaveQuota;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLeaveQuotaMapper extends BaseMapper<HrLeaveQuota> {

    List<HrLeaveQuota> selectByEmployeeAndPeriod(@Param("tenantId") Long tenantId,
                                                 @Param("employeeId") Long employeeId,
                                                 @Param("periodId") Long periodId);

    List<HrLeaveQuota> selectActiveByEmployee(@Param("tenantId") Long tenantId,
                                              @Param("employeeId") Long employeeId);

    long countByEmployeeAndPeriods(@Param("tenantId") Long tenantId,
                                   @Param("employeeId") Long employeeId,
                                   @Param("periodIds") List<Long> periodIds);

    List<HrLeaveQuota> selectByEmployeeOrderDesc(@Param("tenantId") Long tenantId,
                                                 @Param("employeeId") Long employeeId);

    List<HrLeaveQuota> selectByPeriodOrderAsc(@Param("tenantId") Long tenantId,
                                              @Param("periodId") Long periodId);

    HrLeaveQuota selectByEmployeeTypePeriod(@Param("tenantId") Long tenantId,
                                            @Param("employeeId") Long employeeId,
                                            @Param("leaveTypeId") Long leaveTypeId,
                                            @Param("periodId") Long periodId);

    List<HrLeaveQuota> selectQuotaList(@Param("tenantId") Long tenantId,
                                       @Param("employeeId") Long employeeId,
                                       @Param("leaveTypeId") Long leaveTypeId);

    List<HrLeaveQuota> selectAllActiveByTenant(@Param("tenantId") Long tenantId);
}
