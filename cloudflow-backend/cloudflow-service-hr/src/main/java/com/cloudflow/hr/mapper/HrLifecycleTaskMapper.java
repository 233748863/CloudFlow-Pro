package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLifecycleTask;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLifecycleTaskMapper extends BaseMapper<HrLifecycleTask> {

    HrLifecycleTask selectScopedById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    List<HrLifecycleTask> selectByApplicationId(@Param("tenantId") Long tenantId,
                                                @Param("applicationId") Long applicationId);

    List<HrLifecycleTask> selectByOwnerAndStatus(@Param("ownerId") Long ownerId,
                                                 @Param("status") String status);
}
