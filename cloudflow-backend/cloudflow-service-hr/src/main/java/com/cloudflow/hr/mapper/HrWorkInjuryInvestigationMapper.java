package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrWorkInjuryInvestigation;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrWorkInjuryInvestigationMapper extends BaseMapper<HrWorkInjuryInvestigation> {

    List<HrWorkInjuryInvestigation> selectByInjury(@Param("tenantId") Long tenantId,
                                                   @Param("injuryId") Long injuryId);

    HrWorkInjuryInvestigation selectActiveById(@Param("tenantId") Long tenantId,
                                               @Param("id") Long id);
}
