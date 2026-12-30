package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeavePolicyAssignment;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrLeavePolicyAssignmentMapper extends BaseMapper<HrLeavePolicyAssignment> {

    long countByEmployeeAndPeriod(@Param("tenantId") Long tenantId,
                                  @Param("employeeId") Long employeeId,
                                  @Param("leavePeriodId") Long leavePeriodId);

    List<HrLeavePolicyAssignment> selectPendingAllocation(@Param("tenantId") Long tenantId,
                                                          @Param("asOfDate") LocalDate asOfDate);

    List<HrLeavePolicyAssignment> selectByEmployeeAndPeriod(@Param("tenantId") Long tenantId,
                                                            @Param("employeeId") Long employeeId,
                                                            @Param("leavePeriodId") Long leavePeriodId);

    List<HrLeavePolicyAssignment> selectActiveCoveringRange(@Param("tenantId") Long tenantId,
                                                            @Param("employeeId") Long employeeId,
                                                            @Param("leavePeriodId") Long leavePeriodId,
                                                            @Param("requestFrom") LocalDate requestFrom,
                                                            @Param("requestTo") LocalDate requestTo);

    int markAllocated(@Param("tenantId") Long tenantId,
                      @Param("assignmentId") Long assignmentId);

    List<HrLeavePolicyAssignment> selectAssignmentList(@Param("tenantId") Long tenantId,
                                                       @Param("employeeId") Long employeeId,
                                                       @Param("policyId") Long policyId,
                                                       @Param("leavePeriodId") Long leavePeriodId);

    long countByPolicy(@Param("tenantId") Long tenantId,
                       @Param("policyId") Long policyId);
}
