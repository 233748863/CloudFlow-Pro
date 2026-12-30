package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaProjectTemplateMapper extends BaseMapper<OaProjectTemplate> {
    OaProjectTemplate selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaProjectTemplate> selectActiveByTenantOrderByName(@Param("tenantId") Long tenantId);
}
