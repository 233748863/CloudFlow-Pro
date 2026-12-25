package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrWorkInjuryTreatment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrWorkInjuryTreatmentMapper extends BaseMapper<HrWorkInjuryTreatment> {

    List<HrWorkInjuryTreatment> selectByInjury(@Param("tenantId") Long tenantId,
                                               @Param("injuryId") Long injuryId);

    HrWorkInjuryTreatment selectActiveById(@Param("tenantId") Long tenantId,
                                           @Param("id") Long id);
}
