package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface HrEmployeeContractMapper extends BaseMapper<HrEmployeeContract> {

    List<HrEmployeeContract> selectByEmployee(@Param("tenantId") Long tenantId,
                                              @Param("employeeId") Long employeeId);

    List<HrEmployeeContract> selectPendingByEmployee(@Param("tenantId") Long tenantId,
                                                     @Param("employeeId") Long employeeId);

    List<HrEmployeeContract> selectExpiringActive(@Param("employeeId") Long employeeId,
                                                  @Param("startDate") LocalDate startDate,
                                                  @Param("endDate") LocalDate endDate,
                                                  @Param("statuses") List<String> statuses);

    int updateSignStatus(@Param("tenantId") Long tenantId,
                         @Param("id") Long id,
                         @Param("signStatus") String signStatus,
                         @Param("signedAt") LocalDateTime signedAt,
                         @Param("updateTime") LocalDateTime updateTime);
}
