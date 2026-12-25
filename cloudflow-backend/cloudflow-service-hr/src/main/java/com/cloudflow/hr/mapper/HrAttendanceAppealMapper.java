package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrAttendanceAppeal;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrAttendanceAppealMapper extends BaseMapper<HrAttendanceAppeal> {

    Page<HrAttendanceAppeal> selectPageByCondition(Page<HrAttendanceAppeal> page,
                                                   @Param("tenantId") Long tenantId,
                                                   @Param("query") HrAttendanceCommonQueryDTO query);

    HrAttendanceAppeal selectScopedById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    List<HrAttendanceAppeal> selectByEmployeeOrderDesc(@Param("tenantId") Long tenantId,
                                                       @Param("employeeId") Long employeeId);

    long countPendingByRecordId(@Param("tenantId") Long tenantId,
                                @Param("attendanceRecordId") Long attendanceRecordId);
}
