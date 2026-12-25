package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeaveType;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLeaveTypeMapper extends BaseMapper<HrLeaveType> {

    List<HrLeaveType> selectByTenant(@Param("tenantId") Long tenantId);
}
