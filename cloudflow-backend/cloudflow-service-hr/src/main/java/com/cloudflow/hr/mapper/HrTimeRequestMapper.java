package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTimeRequest;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrTimeRequestMapper extends BaseMapper<HrTimeRequest> {
    List<HrTimeRequest> selectApprovedOverlapping(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId,
                                                @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    HrTimeRequest selectByRequestNo(@Param("tenantId") Long tenantId,
                                    @Param("requestNo") String requestNo,
                                    @Param("requestType") String requestType);

    long countPendingOverlappingLeave(@Param("tenantId") Long tenantId,
                                      @Param("employeeId") Long employeeId,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to);

    List<HrTimeRequest> selectApprovedOverlappingLeave(@Param("tenantId") Long tenantId,
                                                       @Param("employeeId") Long employeeId,
                                                       @Param("from") LocalDateTime from,
                                                       @Param("to") LocalDateTime to);

    long countByLeaveType(@Param("tenantId") Long tenantId,
                          @Param("leaveTypeId") Long leaveTypeId);

    List<HrTimeRequest> selectOwnLeaveRequests(@Param("tenantId") Long tenantId,
                                               @Param("employeeId") Long employeeId);

    List<HrTimeRequest> selectActiveByLeaveTypeInRange(@Param("tenantId") Long tenantId,
                                                       @Param("employeeId") Long employeeId,
                                                       @Param("leaveTypeId") Long leaveTypeId,
                                                       @Param("from") LocalDateTime from,
                                                       @Param("to") LocalDateTime to);

    List<HrTimeRequest> selectTimeRequestList(@Param("tenantId") Long tenantId,
                                              @Param("employeeId") Long employeeId,
                                              @Param("leaveTypeId") Long leaveTypeId,
                                              @Param("requestType") String requestType,
                                              @Param("status") String status);

    int updateStatusCancelled(@Param("tenantId") Long tenantId,
                              @Param("id") Long id,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
