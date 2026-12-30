package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrSalarySlipMapper extends BaseMapper<HrSalarySlip> {

    int restoreSettlementSalary(@Param("tenantId") Long tenantId,
                                @Param("id") Long id,
                                @Param("employeeId") Long employeeId,
                                @Param("expectedVersion") Integer expectedVersion,
                                @Param("originalSettlementId") Long originalSettlementId,
                                @Param("originalState") String originalState,
                                @Param("updateBy") String updateBy,
                                @Param("updateTime") LocalDateTime updateTime);

    List<HrSalarySlip> selectRecentPaidSlips(@Param("tenantId") Long tenantId,
                                             @Param("employeeId") Long employeeId,
                                             @Param("limit") int limit);

    Page<HrSalarySlip> selectMySlipPage(Page<HrSalarySlip> page,
                                        @Param("tenantId") Long tenantId,
                                        @Param("employeeId") Long employeeId,
                                        @Param("periodMonth") String periodMonth,
                                        @Param("status") String status);

    List<HrSalarySlip> selectMyPublishedSlips(@Param("tenantId") Long tenantId,
                                              @Param("employeeId") Long employeeId,
                                              @Param("limit") int limit);

    long countByEmployeeAndMonth(@Param("tenantId") Long tenantId,
                                 @Param("employeeId") Long employeeId,
                                 @Param("periodMonth") String periodMonth);

    List<HrSalarySlip> selectActiveByBatchAndEmployee(@Param("tenantId") Long tenantId,
                                                      @Param("employeeId") Long employeeId,
                                                      @Param("batchId") Long batchId);

    int confirmSlip(@Param("tenantId") Long tenantId,
                    @Param("id") Long id,
                    @Param("confirmedTime") LocalDateTime confirmedTime,
                    @Param("updateTime") LocalDateTime updateTime);

    int updateDigest(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("digestSha256") String digestSha256,
                     @Param("updateTime") LocalDateTime updateTime);

    List<HrSalarySlip> selectNonCancelledByEmployee(@Param("tenantId") Long tenantId,
                                                    @Param("employeeId") Long employeeId);

    List<HrSalarySlip> selectPaidByEmployeeAndMonth(@Param("tenantId") Long tenantId,
                                                    @Param("employeeId") Long employeeId,
                                                    @Param("periodMonth") String periodMonth);

    List<HrSalarySlip> selectStandaloneNonCancelledInRange(@Param("tenantId") Long tenantId,
                                                           @Param("startMonth") String startMonth,
                                                           @Param("endMonth") String endMonth);

    List<HrSalarySlip> selectStandaloneUnfinishedInRange(@Param("tenantId") Long tenantId,
                                                         @Param("startMonth") String startMonth,
                                                         @Param("endMonth") String endMonth);

    List<HrSalarySlip> selectNonCancelledOrderPeriodAsc(@Param("tenantId") Long tenantId,
                                                        @Param("employeeId") Long employeeId);

    List<HrSalarySlip> selectAllActiveByEmployeeOrderIdAsc(@Param("tenantId") Long tenantId,
                                                           @Param("employeeId") Long employeeId);

    int softDeleteByBatchId(@Param("tenantId") Long tenantId,
                            @Param("batchId") Long batchId);

    List<HrSalarySlip> selectActiveByBatchId(@Param("tenantId") Long tenantId,
                                             @Param("batchId") Long batchId);
}
