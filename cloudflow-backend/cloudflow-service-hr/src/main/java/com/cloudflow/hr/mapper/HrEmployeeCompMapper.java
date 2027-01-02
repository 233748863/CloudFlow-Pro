package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmployeeComp;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrEmployeeCompMapper extends BaseMapper<HrEmployeeComp> {

    List<HrEmployeeComp> selectEmployeeCompList(@Param("tenantId") Long tenantId,
                                                @Param("employeeId") Long employeeId,
                                                @Param("structureId") Long structureId,
                                                @Param("gradeId") Long gradeId,
                                                @Param("status") String status);

    List<HrEmployeeComp> selectEffectiveActiveTopN(@Param("tenantId") Long tenantId,
                                                   @Param("employeeId") Long employeeId,
                                                   @Param("asOfDate") LocalDate asOfDate,
                                                   @Param("limit") int limit);

    List<HrEmployeeComp> selectEffectiveActiveAsc(@Param("tenantId") Long tenantId,
                                                  @Param("employeeId") Long employeeId,
                                                  @Param("asOfDate") LocalDate asOfDate);

    HrEmployeeComp selectLatestByEmployee(@Param("employeeId") Long employeeId);

    List<HrEmployeeComp> selectByEmployee(@Param("tenantId") Long tenantId,
                                          @Param("employeeId") Long employeeId);
}
