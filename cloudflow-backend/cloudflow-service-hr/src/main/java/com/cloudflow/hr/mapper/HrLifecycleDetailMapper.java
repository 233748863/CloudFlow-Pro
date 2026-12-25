package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLifecycleDetail;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLifecycleDetailMapper extends BaseMapper<HrLifecycleDetail> {

    HrLifecycleDetail selectOnboardingDetail(@Param("tenantId") Long tenantId,
                                             @Param("applicationId") Long applicationId);

    List<HrLifecycleDetail> selectByApplicationId(@Param("tenantId") Long tenantId,
                                                  @Param("applicationId") Long applicationId);

    List<HrLifecycleDetail> selectByApplicationIds(@Param("tenantId") Long tenantId,
                                                   @Param("applicationIds") List<Long> applicationIds);

    List<HrLifecycleDetail> selectOnboardingDetailsByAppIds(@Param("tenantId") Long tenantId,
                                                            @Param("applicationIds") List<Long> applicationIds);
}
