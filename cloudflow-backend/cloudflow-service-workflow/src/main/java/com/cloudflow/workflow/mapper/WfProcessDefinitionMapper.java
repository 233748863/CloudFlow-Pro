package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 流程定义 Mapper 接口（100% SQL 位于 WfProcessDefinitionMapper.xml）。
 */
@Mapper
public interface WfProcessDefinitionMapper extends BaseMapper<WfProcessDefinition> {

    int deletePhysicalById(@Param("definitionId") String definitionId);

    long countPublishedActive(@Param("tenantId") Long tenantId);

    List<WfProcessDefinition> selectPublishedActivePage(@Param("tenantId") Long tenantId,
                                                        @Param("offset") long offset,
                                                        @Param("limit") long limit);

    List<WfProcessDefinition> selectPublishedActiveByTenant(@Param("tenantId") Long tenantId,
                                                            @Param("categoryId") Long categoryId,
                                                            @Param("keyword") String keyword);

    WfProcessDefinition selectLatestPublishedByKey(@Param("tenantId") Long tenantId,
                                                   @Param("processKey") String processKey);

    List<WfProcessDefinition> selectVersionsByKey(@Param("tenantId") Long tenantId,
                                                  @Param("processKey") String processKey);

    WfProcessDefinition selectLatestVersionByKey(@Param("tenantId") Long tenantId,
                                                 @Param("processKey") String processKey);

    WfProcessDefinition selectVersionBySemanticNumber(@Param("tenantId") Long tenantId,
                                                      @Param("processKey") String processKey,
                                                      @Param("currentVersion") String currentVersion);
}
