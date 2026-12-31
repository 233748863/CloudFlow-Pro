package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfAgentRule;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfAgentRuleMapper extends BaseMapper<WfAgentRule> {
    List<WfAgentRule> selectByPrincipal(@Param("tenantId") Long tenantId, @Param("principalUserId") Long principalUserId);
    List<WfAgentRule> selectActiveForPrincipal(@Param("tenantId") Long tenantId,
                                               @Param("principalUserId") Long principalUserId,
                                               @Param("now") LocalDateTime now);
    List<WfAgentRule> selectAllActiveRules(@Param("now") LocalDateTime now);
    List<WfAgentRule> selectExpiredRules(@Param("now") LocalDateTime now);
}
