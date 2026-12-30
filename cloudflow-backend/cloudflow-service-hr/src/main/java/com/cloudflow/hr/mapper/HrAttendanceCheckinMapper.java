package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrAttendanceCheckin;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface HrAttendanceCheckinMapper extends BaseMapper<HrAttendanceCheckin> {
    List<HrAttendanceCheckin> selectEmployeeDates(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId,
                                                  @Param("from") LocalDate from, @Param("to") LocalDate to);

    List<HrAttendanceCheckin> selectDuplicateCheckin(@Param("tenantId") Long tenantId,
                                                     @Param("employeeId") Long employeeId,
                                                     @Param("checkTime") LocalDateTime checkTime,
                                                     @Param("logType") String logType,
                                                     @Param("checkMethod") String checkMethod);

    List<HrAttendanceCheckin> selectByEmployeeDateRangeOrderAsc(@Param("tenantId") Long tenantId,
                                                                @Param("employeeId") Long employeeId,
                                                                @Param("from") LocalDate from,
                                                                @Param("to") LocalDate to);

    long countByShiftId(@Param("tenantId") Long tenantId, @Param("shiftId") Long shiftId);

    int updateAttendanceRecordId(@Param("tenantId") Long tenantId,
                                 @Param("employeeId") Long employeeId,
                                 @Param("attendanceDate") LocalDate attendanceDate,
                                 @Param("attendanceRecordId") Long attendanceRecordId);
}
