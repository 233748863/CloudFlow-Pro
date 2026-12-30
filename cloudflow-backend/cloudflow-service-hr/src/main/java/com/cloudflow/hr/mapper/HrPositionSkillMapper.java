package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPositionSkill;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrPositionSkillMapper extends BaseMapper<HrPositionSkill> {

    List<HrPositionSkill> selectByPositionIds(@Param("tenantId") Long tenantId,
                                              @Param("positionIds") Collection<Long> positionIds);

    List<HrPositionSkill> selectByPositionId(@Param("tenantId") Long tenantId,
                                             @Param("positionId") Long positionId);

    int deleteByPositionId(@Param("tenantId") Long tenantId,
                           @Param("positionId") Long positionId);
}
