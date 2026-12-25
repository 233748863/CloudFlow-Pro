package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.dto.lifecycle.HrLifecycleCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrLifecycleApplication;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrLifecycleApplicationMapper extends BaseMapper<HrLifecycleApplication> {

    HrLifecycleApplication lockForUpdate(@Param("tenantId") Long tenantId,
                                         @Param("id") Long id);

    HrEmployee lockEmployee(@Param("tenantId") Long tenantId,
                            @Param("id") Long id);

    List<HrLifecycleApplication> selectListByCondition(@Param("tenantId") Long tenantId,
                                                       @Param("query") HrLifecycleCommonQueryDTO query);

    HrLifecycleApplication selectScopedById(@Param("tenantId") Long tenantId,
                                            @Param("id") Long id);

    Long selectFirstIdByCandidateAndType(@Param("tenantId") Long tenantId,
                                         @Param("candidateId") Long candidateId,
                                         @Param("type") String type);

    List<Long> selectActiveOnboardingIds(@Param("tenantId") Long tenantId,
                                         @Param("excludeId") Long excludeId);

    Page<HrLifecycleApplication> selectResignationPage(Page<HrLifecycleApplication> page,
                                                       @Param("tenantId") Long tenantId,
                                                       @Param("employeeIds") List<Long> employeeIds,
                                                       @Param("statuses") Collection<String> statuses,
                                                       @Param("keyword") String keyword,
                                                       @Param("namedEmployeeIds") List<Long> namedEmployeeIds);
}
