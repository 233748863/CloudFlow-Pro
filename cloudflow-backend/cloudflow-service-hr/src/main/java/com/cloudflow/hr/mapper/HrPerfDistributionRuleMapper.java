package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerfDistributionRule;
import org.apache.ibatis.annotations.Param;

public interface HrPerfDistributionRuleMapper extends BaseMapper<HrPerfDistributionRule> {

    HrPerfDistributionRule selectLatestActiveStandalone(@Param("tenantId") Long tenantId,
                                                        @Param("objectiveId") Long objectiveId);
}
