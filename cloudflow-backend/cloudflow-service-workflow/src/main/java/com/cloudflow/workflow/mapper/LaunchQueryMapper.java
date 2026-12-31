package com.cloudflow.workflow.mapper;

import com.cloudflow.workflow.domain.vo.launch.LaunchVos;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LaunchQueryMapper {
    List<LaunchVos.CatalogProcessItemVO> selectActiveLaunchCatalog(@Param("tenantId") Long tenantId);
    List<String> selectRecentInitiatedDefinitionIds(@Param("tenantId") Long tenantId,
                                                    @Param("userId") Long userId,
                                                    @Param("limit") int limit);
    List<LaunchVos.DraftBriefVO> selectRecentDraftBriefs(@Param("tenantId") Long tenantId,
                                                         @Param("userId") Long userId,
                                                         @Param("limit") int limit);
}
