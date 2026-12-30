package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrScheduleAssignment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrScheduleAssignmentMapper extends BaseMapper<HrScheduleAssignment> {

    List<HrScheduleAssignment> selectListByCondition(@Param("tenantId") Long tenantId,
                                                     @Param("shiftId") Long shiftId,
                                                     @Param("ruleId") Long ruleId);

    long countByShiftOrRule(@Param("tenantId") Long tenantId,
                            @Param("shiftId") Long shiftId,
                            @Param("ruleId") Long ruleId);
}
