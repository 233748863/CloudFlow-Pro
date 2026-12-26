package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.SysSupplier;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaOperationsReminderMapper {
    List<SysSupplier> unscoredSuppliers(@Param("tenantId") Long tenantId, @Param("from") LocalDate from, @Param("to") LocalDate to);
    List<Long> activeProjectUserIds(@Param("tenantId") Long tenantId, @Param("from") LocalDate from, @Param("to") LocalDate to);
    List<Long> submittedTimesheetEmployeeIds(@Param("tenantId") Long tenantId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
