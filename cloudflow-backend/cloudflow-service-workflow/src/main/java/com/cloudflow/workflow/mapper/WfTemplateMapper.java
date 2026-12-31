package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.entity.WfTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTemplateMapper extends BaseMapper<WfTemplate> {
    IPage<WfTemplate> selectTemplatePage(Page<WfTemplate> page,
                                         @Param("tenantId") Long tenantId,
                                         @Param("categoryId") Long categoryId,
                                         @Param("keyword") String keyword,
                                         @Param("source") String source,
                                         @Param("sortBy") String sortBy);
    WfTemplate selectAccessibleById(@Param("tenantId") Long tenantId, @Param("templateId") String templateId);
    int incrementUsageCount(@Param("templateId") String templateId);
}
