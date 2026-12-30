package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface HrEmployeeContractMapper extends BaseMapper<HrEmployeeContract> {

    HrEmployeeContract selectScopedById(@Param("tenantId") Long tenantId,
                                        @Param("id") Long id);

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

    List<HrEmployeeContract> selectExpiringForJob(@Param("tenantId") Long tenantId,
                                                  @Param("today") LocalDate today,
                                                  @Param("threshold") LocalDate threshold);

    int markExpiring(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    List<HrEmployeeContract> selectExpiredForJob(@Param("tenantId") Long tenantId,
                                                 @Param("today") LocalDate today);

    int markExpired(@Param("tenantId") Long tenantId,
                    @Param("id") Long id,
                    @Param("updateBy") String updateBy,
                    @Param("updateTime") LocalDateTime updateTime);
}
