package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectTemplateTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaProjectTemplateTaskMapper extends BaseMapper<OaProjectTemplateTask> {

    OaProjectTemplateTask selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaProjectTemplateTask> selectActiveByTemplateId(@Param("tenantId") Long tenantId,
                                                         @Param("templateId") Long templateId);

    int softDeleteByTemplateId(@Param("tenantId") Long tenantId,
                               @Param("templateId") Long templateId);
}
