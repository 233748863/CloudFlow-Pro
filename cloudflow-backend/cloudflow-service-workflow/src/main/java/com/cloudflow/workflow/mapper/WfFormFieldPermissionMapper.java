package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfFormFieldPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface WfFormFieldPermissionMapper extends BaseMapper<WfFormFieldPermission> {

    List<WfFormFieldPermission> selectByTenantAndDefinition(@Param("tenantId") Long tenantId,
                                                            @Param("definitionId") String definitionId);

    int deleteByTenantAndDefinition(@Param("tenantId") Long tenantId,
                                    @Param("definitionId") String definitionId);
}
