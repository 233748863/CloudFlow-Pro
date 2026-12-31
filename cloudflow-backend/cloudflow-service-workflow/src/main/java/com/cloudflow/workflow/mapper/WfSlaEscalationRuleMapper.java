package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfSlaEscalationRule;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfSlaEscalationRuleMapper extends BaseMapper<WfSlaEscalationRule> {
    List<WfSlaEscalationRule> selectByTenant(@Param("tenantId") Long tenantId);
    List<WfSlaEscalationRule> selectEnabledByModule(@Param("tenantId") Long tenantId,
                                                    @Param("businessModule") String businessModule);
    WfSlaEscalationRule selectByModuleAndLevel(@Param("tenantId") Long tenantId,
                                               @Param("businessModule") String businessModule,
                                               @Param("levelNo") Integer levelNo);
}
