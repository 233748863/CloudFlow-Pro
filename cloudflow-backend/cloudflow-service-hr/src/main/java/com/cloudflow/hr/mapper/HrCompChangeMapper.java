package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrCompChange;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrCompChangeMapper extends BaseMapper<HrCompChange> {

    IPage<HrCompChange> selectCompChangePage(Page<HrCompChange> page,
                                             @Param("tenantId") Long tenantId,
                                             @Param("employeeId") Long employeeId,
                                             @Param("status") String status,
                                             @Param("keyword") String keyword,
                                             @Param("scopeMode") String scopeMode,
                                             @Param("userId") Long userId,
                                             @Param("deptIds") List<Long> deptIds);

    List<HrCompChange> selectByEmployeeAndSourceBizType(@Param("tenantId") Long tenantId,
                                                        @Param("employeeId") Long employeeId,
                                                        @Param("sourceBizType") String sourceBizType);

    List<HrCompChange> selectApprovedPayrollVariables(@Param("tenantId") Long tenantId,
                                                      @Param("employeeId") Long employeeId,
                                                      @Param("payrollPeriodId") Long payrollPeriodId,
                                                      @Param("startDate") LocalDate startDate,
                                                      @Param("endDate") LocalDate endDate);

    HrCompChange selectBySourceBiz(@Param("tenantId") Long tenantId,
                                   @Param("sourceBizType") String sourceBizType,
                                   @Param("sourceBizId") String sourceBizId);
}
