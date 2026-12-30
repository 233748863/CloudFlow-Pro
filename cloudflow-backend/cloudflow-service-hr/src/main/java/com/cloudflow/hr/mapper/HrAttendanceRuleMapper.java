package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrAttendanceRule;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrAttendanceRuleMapper extends BaseMapper<HrAttendanceRule> {

    long countByShiftId(@Param("tenantId") Long tenantId, @Param("shiftId") Long shiftId);

    List<HrAttendanceRule> selectListByCondition(@Param("tenantId") Long tenantId,
                                                 @Param("keyword") String keyword,
                                                 @Param("shiftId") Long shiftId);

    List<HrAttendanceRule> selectByTenantAndStatus(@Param("tenantId") Long tenantId,
                                                   @Param("status") Integer status);
}
