package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeaveLedger;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrLeaveLedgerMapper extends BaseMapper<HrLeaveLedger> {

    long countByLeaveType(@Param("tenantId") Long tenantId,
                          @Param("leaveTypeId") Long leaveTypeId);

    List<HrLeaveLedger> selectBySourceAndEmployeeType(@Param("tenantId") Long tenantId,
                                                      @Param("sourceBizType") String sourceBizType,
                                                      @Param("sourceBizId") String sourceBizId,
                                                      @Param("employeeId") Long employeeId,
                                                      @Param("leaveTypeId") Long leaveTypeId);

    List<HrLeaveLedger> selectExpiredCarryForwardCredits(@Param("tenantId") Long tenantId,
                                                         @Param("asOfDate") LocalDate asOfDate);

    List<HrLeaveLedger> selectPeriodLedger(@Param("tenantId") Long tenantId,
                                           @Param("employeeId") Long employeeId,
                                           @Param("leaveTypeId") Long leaveTypeId,
                                           @Param("leavePeriodId") Long leavePeriodId);

    List<HrLeaveLedger> selectLedgerFiltered(@Param("tenantId") Long tenantId,
                                             @Param("employeeId") Long employeeId,
                                             @Param("leaveTypeId") Long leaveTypeId,
                                             @Param("leavePeriodId") Long leavePeriodId);

    List<HrLeaveLedger> selectByOperationSource(@Param("tenantId") Long tenantId,
                                                @Param("employeeId") Long employeeId,
                                                @Param("leaveTypeId") Long leaveTypeId,
                                                @Param("leavePeriodId") Long leavePeriodId,
                                                @Param("sourceBizType") String sourceBizType,
                                                @Param("sourceBizId") String sourceBizId);

    long countAllocationBySource(@Param("tenantId") Long tenantId,
                                 @Param("employeeId") Long employeeId,
                                 @Param("leaveTypeId") Long leaveTypeId,
                                 @Param("leavePeriodId") Long leavePeriodId,
                                 @Param("sourceBizType") String sourceBizType,
                                 @Param("sourceBizId") String sourceBizId);

    long countByRequestAndType(@Param("tenantId") Long tenantId,
                               @Param("sourceBizId") String sourceBizId,
                               @Param("transactionType") String transactionType);

    List<HrLeaveLedger> selectRequestFreezes(@Param("tenantId") Long tenantId,
                                             @Param("sourceBizId") String sourceBizId);

    long countByRequestPeriodAndType(@Param("tenantId") Long tenantId,
                                     @Param("sourceBizId") String sourceBizId,
                                     @Param("leavePeriodId") Long leavePeriodId,
                                     @Param("transactionType") String transactionType);

    List<HrLeaveLedger> selectAllByTenant(@Param("tenantId") Long tenantId);

    long countByReversalOfId(@Param("tenantId") Long tenantId,
                             @Param("reversalOfId") Long reversalOfId);

    HrLeaveLedger selectBySourceEventKey(@Param("tenantId") Long tenantId,
                                         @Param("sourceEventKey") String sourceEventKey);

    List<HrLeaveLedger> selectByReversalOfId(@Param("tenantId") Long tenantId,
                                             @Param("reversalOfId") Long reversalOfId);

    long countByPeriod(@Param("tenantId") Long tenantId,
                       @Param("leavePeriodId") Long leavePeriodId);

    List<HrLeaveLedger> selectByEmployeeOrderLedgerIdAsc(@Param("tenantId") Long tenantId,
                                                         @Param("employeeId") Long employeeId);
}
