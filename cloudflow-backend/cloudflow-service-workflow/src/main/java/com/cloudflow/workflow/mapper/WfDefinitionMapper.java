package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfDefinitionMapper extends BaseMapper<WfDefinition> {
    WfDefinition selectByTenantAndKey(@Param("tenantId") Long tenantId, @Param("processKey") String processKey);
    WfDefinition selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("definitionId") String definitionId);
    IPage<DefinitionVos.DefinitionItemVO> selectDefinitionPage(Page<DefinitionVos.DefinitionItemVO> page,
                                                               @Param("tenantId") Long tenantId,
                                                               @Param("q") DefinitionDtos.DefinitionQuery query);
    List<WfDefinition> selectByIds(@Param("tenantId") Long tenantId, @Param("ids") List<String> ids);
    int countByCategory(@Param("tenantId") Long tenantId, @Param("categoryId") Long categoryId);
}
