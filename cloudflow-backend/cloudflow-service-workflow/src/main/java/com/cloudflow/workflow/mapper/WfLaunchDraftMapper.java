package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfLaunchDraft;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfLaunchDraftMapper extends BaseMapper<WfLaunchDraft> {
    WfLaunchDraft selectByUserAndDef(@Param("tenantId") Long tenantId,
                                     @Param("userId") Long userId,
                                     @Param("definitionId") String definitionId);
    WfLaunchDraft selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("draftId") String draftId);
    List<WfLaunchDraft> selectRecentByUser(@Param("tenantId") Long tenantId,
                                           @Param("userId") Long userId,
                                           @Param("limit") int limit);
    long countByUser(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
    int deleteExpired(@Param("now") LocalDateTime now);
}
