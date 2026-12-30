package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.dto.employee.HrEmployeeCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.service.HrEmployeeReadScope;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrEmployeeMapper extends BaseMapper<HrEmployee> {

    HrEmployee selectAttendanceById(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId);

    HrEmployee selectActiveByUserId(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    List<HrEmployee> selectAttendanceCandidates(@Param("tenantId") Long tenantId,
                                                @Param("employeeIds") List<Long> employeeIds,
                                                @Param("deptIds") List<Long> deptIds);

    Page<HrEmployee> selectScopedPage(Page<HrEmployee> page,
                                      @Param("tenantId") Long tenantId,
                                      @Param("query") HrEmployeeCommonQueryDTO query,
                                      @Param("scope") HrEmployeeReadScope scope);

    HrEmployee selectScopedById(@Param("tenantId") Long tenantId,
                                @Param("id") Long id,
                                @Param("scope") HrEmployeeReadScope scope);

    HrEmployee selectByTenantAndUserId(@Param("tenantId") Long tenantId,
                                       @Param("userId") Long userId);

    int softDeleteById(@Param("tenantId") Long tenantId,
                       @Param("id") Long id,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    List<HrEmployee> selectDeptPeers(@Param("tenantId") Long tenantId,
                                     @Param("deptId") Long deptId,
                                     @Param("excludeEmployeeId") Long excludeEmployeeId);

    List<HrEmployee> selectByIdsOrDepts(@Param("tenantId") Long tenantId,
                                        @Param("employeeIds") List<Long> employeeIds,
                                        @Param("deptIds") List<Long> deptIds);

    long countActiveByEmployeeNo(@Param("tenantId") Long tenantId,
                                 @Param("employeeNo") String employeeNo);

    long countActiveByUserId(@Param("tenantId") Long tenantId,
                             @Param("userId") Long userId);

    List<HrEmployee> selectAllActiveByUserId(@Param("tenantId") Long tenantId,
                                             @Param("userId") Long userId);

    HrEmployee selectActiveByTenantAndId(@Param("tenantId") Long tenantId,
                                         @Param("id") Long id);

    List<HrEmployee> selectScopeFieldsByIds(@Param("tenantId") Long tenantId,
                                            @Param("ids") List<Long> ids);

    long countByUserId(@Param("userId") Long userId);

    HrEmployee selectFirstActiveByUserId(@Param("userId") Long userId);

    List<Long> selectAllActiveIdsByTenant(@Param("tenantId") Long tenantId);
}
