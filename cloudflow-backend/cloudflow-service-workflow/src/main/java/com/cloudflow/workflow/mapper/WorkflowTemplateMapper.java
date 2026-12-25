package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WorkflowTemplate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 流程模板 Mapper 接口（100% SQL 位于 WorkflowTemplateMapper.xml）。
 */
@Mapper
public interface WorkflowTemplateMapper extends BaseMapper<WorkflowTemplate> {

    int countWorkflowsByTemplateId(@Param("templateId") String templateId);

    int incrementUsageCount(@Param("templateId") String templateId);

    long countByFilter(@Param("tenantId") Long tenantId,
                       @Param("status") String status,
                       @Param("categoryId") Long categoryId,
                       @Param("tags") List<String> tags,
                       @Param("keyword") String keyword);

    List<WorkflowTemplate> selectPageByFilter(@Param("tenantId") Long tenantId,
                                              @Param("status") String status,
                                              @Param("categoryId") Long categoryId,
                                              @Param("tags") List<String> tags,
                                              @Param("keyword") String keyword,
                                              @Param("offset") long offset,
                                              @Param("limit") long limit);

    List<WorkflowTemplate> selectActiveTagsSource(@Param("tenantId") Long tenantId);
}
