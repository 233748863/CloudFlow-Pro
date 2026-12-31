package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfDefinitionVersionMapper extends BaseMapper<WfDefinitionVersion> {
    WfDefinitionVersion selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("versionId") String versionId);
    WfDefinitionVersion selectByDefAndVersionNo(@Param("tenantId") Long tenantId,
                                                @Param("definitionId") String definitionId,
                                                @Param("versionNo") Integer versionNo);
    List<WfDefinitionVersion> selectByDefinitionId(@Param("tenantId") Long tenantId,
                                                   @Param("definitionId") String definitionId);
    Integer selectMaxVersionNo(@Param("tenantId") Long tenantId, @Param("definitionId") String definitionId);
    int deprecatePublishedVersions(@Param("tenantId") Long tenantId,
                                   @Param("definitionId") String definitionId,
                                   @Param("excludeVersionId") String excludeVersionId);
    long countActiveByFormId(@Param("tenantId") Long tenantId, @Param("formId") String formId);
}
