package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEarnedLeaveSchedule;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrEarnedLeaveScheduleMapper extends BaseMapper<HrEarnedLeaveSchedule> {

    List<HrEarnedLeaveSchedule> selectPendingUntilDate(@Param("tenantId") Long tenantId,
                                                       @Param("employeeId") Long employeeId,
                                                       @Param("untilDate") LocalDate untilDate);

    long countExistingSchedule(@Param("tenantId") Long tenantId,
                               @Param("employeeId") Long employeeId,
                               @Param("leaveTypeId") Long leaveTypeId,
                               @Param("leavePeriodId") Long leavePeriodId,
                               @Param("scheduleDate") LocalDate scheduleDate);

    List<HrEarnedLeaveSchedule> selectDuePending(@Param("tenantId") Long tenantId,
                                                 @Param("asOfDate") LocalDate asOfDate);
}
