package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrWorkInjuryRehabilitation;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrWorkInjuryRehabilitationMapper extends BaseMapper<HrWorkInjuryRehabilitation> {

    List<HrWorkInjuryRehabilitation> selectByInjury(@Param("tenantId") Long tenantId,
                                                    @Param("injuryId") Long injuryId);

    HrWorkInjuryRehabilitation selectActiveById(@Param("tenantId") Long tenantId,
                                                @Param("id") Long id);
}
