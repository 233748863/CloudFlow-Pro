package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerfDistributionRule;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrPerfDistributionRuleMapper extends BaseMapper<HrPerfDistributionRule> {

    HrPerfDistributionRule selectScopedById(@Param("tenantId") Long tenantId,
                                            @Param("id") Long id);

    List<HrPerfDistributionRule> selectRuleList(@Param("tenantId") Long tenantId,
                                                @Param("objectiveId") Long objectiveId);

    HrPerfDistributionRule selectLatestActiveStandalone(@Param("tenantId") Long tenantId,
                                                        @Param("objectiveId") Long objectiveId);

    List<HrPerfDistributionRule> selectActiveByCycle(@Param("tenantId") Long tenantId,
                                                     @Param("cycleId") Long cycleId);
}
