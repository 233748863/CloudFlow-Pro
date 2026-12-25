package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrAttendanceRule;
import org.apache.ibatis.annotations.Param;

public interface HrAttendanceRuleMapper extends BaseMapper<HrAttendanceRule> {

    long countByShiftId(@Param("tenantId") Long tenantId, @Param("shiftId") Long shiftId);
}
