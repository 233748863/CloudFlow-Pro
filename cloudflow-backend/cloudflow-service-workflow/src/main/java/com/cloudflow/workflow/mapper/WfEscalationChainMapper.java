package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfEscalationChain;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 超时升级链配置 Mapper。
 */
@Mapper
public interface WfEscalationChainMapper extends BaseMapper<WfEscalationChain> {

    WfEscalationChain selectMinActiveTimeout(@Param("tenantId") Long tenantId);

    List<WfEscalationChain> selectMatchedChains(@Param("tenantId") Long tenantId,
                                                @Param("bizModule") String bizModule,
                                                @Param("timeoutMinutes") long timeoutMinutes);
}
