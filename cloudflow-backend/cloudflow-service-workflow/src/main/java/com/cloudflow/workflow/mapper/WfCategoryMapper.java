package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfCategory;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfCategoryMapper extends BaseMapper<WfCategory> {
    List<WfCategory> selectAllActiveByTenant(@Param("tenantId") Long tenantId);
    List<WfCategory> selectAllByTenant(@Param("tenantId") Long tenantId);
    WfCategory selectByTenantAndCode(@Param("tenantId") Long tenantId, @Param("categoryCode") String categoryCode);
    int countChildren(@Param("tenantId") Long tenantId, @Param("parentId") Long parentId);
    int countBoundDefinitions(@Param("tenantId") Long tenantId, @Param("categoryId") Long categoryId);
}
