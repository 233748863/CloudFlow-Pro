package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeaveType;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLeaveTypeMapper extends BaseMapper<HrLeaveType> {

    HrLeaveType selectScopedById(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id);

    List<HrLeaveType> selectByTenant(@Param("tenantId") Long tenantId);

    List<HrLeaveType> selectLeaveTypesByKeyword(@Param("tenantId") Long tenantId,
                                                @Param("keyword") String keyword);
}
