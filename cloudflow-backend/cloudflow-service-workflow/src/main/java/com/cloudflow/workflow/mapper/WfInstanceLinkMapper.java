package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfInstanceLink;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfInstanceLinkMapper extends BaseMapper<WfInstanceLink> {
    List<WfInstanceLink> selectBySourceInstance(@Param("tenantId") Long tenantId,
                                                @Param("sourceInstanceId") String sourceInstanceId);
    List<WfInstanceLink> selectByTargetInstance(@Param("tenantId") Long tenantId,
                                                @Param("targetInstanceId") String targetInstanceId);
    List<String> selectLockedTargetIds(@Param("tenantId") Long tenantId,
                                       @Param("sourceProcessKey") String sourceProcessKey);
    int releaseBySourceInstance(@Param("tenantId") Long tenantId,
                                @Param("sourceInstanceId") String sourceInstanceId);
}
