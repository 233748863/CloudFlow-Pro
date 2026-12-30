package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrWorkInjury;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrWorkInjuryMapper extends BaseMapper<HrWorkInjury> {

    HrWorkInjury selectScopedById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    HrWorkInjury selectForUpdate(@Param("tenantId") Long tenantId, @Param("id") Long id);

    int markDetermining(@Param("tenantId") Long tenantId,
                        @Param("id") Long id,
                        @Param("expectedStatus") String expectedStatus,
                        @Param("updateTime") LocalDateTime updateTime);

    int closeInjury(@Param("tenantId") Long tenantId,
                    @Param("id") Long id,
                    @Param("closeReason") String closeReason,
                    @Param("closedAt") LocalDateTime closedAt,
                    @Param("updateBy") String updateBy);

    int markDeterminedAt(@Param("tenantId") Long tenantId,
                         @Param("id") Long id,
                         @Param("determinedAt") LocalDateTime determinedAt,
                         @Param("updateTime") LocalDateTime updateTime);

    Page<HrWorkInjury> selectScopedPage(Page<HrWorkInjury> page,
                                        @Param("tenantId") Long tenantId,
                                        @Param("employeeId") Long employeeId,
                                        @Param("status") String status,
                                        @Param("injuryLevel") String injuryLevel,
                                        @Param("keyword") String keyword,
                                        @Param("dsType") Integer dsType,
                                        @Param("dsDeptId") Long dsDeptId,
                                        @Param("dsDeptIds") List<Long> dsDeptIds,
                                        @Param("dsUserId") Long dsUserId);
}
