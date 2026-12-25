package com.cloudflow.common.holiday.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.cloudflow.common.holiday.domain.EmployeeCalendarAssignment;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 员工排班、部门归属查询（纯 MyBatis XML 映射，无 default 方法或注解 SQL）。
 */
@Mapper
public interface HolidayResolverMapper {

    List<EmployeeCalendarAssignment> selectEmployeeCalendarAssignments(@Param("employeeId") Long employeeId,
            @Param("firstDate") LocalDate firstDate, @Param("lastDate") LocalDate lastDate, @Param("tenantId") Long tenantId);

    Long selectEmployeeDeptId(@Param("employeeId") Long employeeId, @Param("tenantId") Long tenantId);

    Long selectAssignedShiftId(@Param("employeeId") Long employeeId, @Param("date") LocalDate date,
                               @Param("tenantId") Long tenantId);

    Long selectAssignedRuleId(@Param("employeeId") Long employeeId, @Param("date") LocalDate date,
                              @Param("tenantId") Long tenantId);

    Long selectShiftCalendarId(@Param("shiftId") Long shiftId, @Param("tenantId") Long tenantId);

    Long selectDeptCalendarId(@Param("deptId") Long deptId, @Param("tenantId") Long tenantId);

    @InterceptorIgnore(tenantLine = "true")
    boolean hasShiftCalendarColumn();

    long countDeptCalendarReferences(@Param("calendarId") Long calendarId, @Param("tenantId") Long tenantId);

    long countShiftCalendarReferences(@Param("calendarId") Long calendarId, @Param("tenantId") Long tenantId);

    @InterceptorIgnore(tenantLine = "true")
    boolean hasCrmSlaCalendarColumn();

    long countCrmSlaCalendarReferences(@Param("calendarId") Long calendarId, @Param("tenantId") Long tenantId);
}
