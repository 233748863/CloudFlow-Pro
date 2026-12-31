package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfNodeFieldPermission;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfNodeFieldPermissionMapper extends BaseMapper<WfNodeFieldPermission> {
    List<WfNodeFieldPermission> selectByVersionId(@Param("tenantId") Long tenantId,
                                                  @Param("definitionVersionId") String definitionVersionId);
    List<WfNodeFieldPermission> selectByVersionAndNode(@Param("tenantId") Long tenantId,
                                                       @Param("definitionVersionId") String definitionVersionId,
                                                       @Param("nodeKey") String nodeKey);
    int deleteByVersionId(@Param("tenantId") Long tenantId,
                          @Param("definitionVersionId") String definitionVersionId);
    int batchInsert(@Param("items") List<WfNodeFieldPermission> items);
}
