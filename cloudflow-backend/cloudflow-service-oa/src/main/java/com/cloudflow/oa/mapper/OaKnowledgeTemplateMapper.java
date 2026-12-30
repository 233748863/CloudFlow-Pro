package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaKnowledgeTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaKnowledgeTemplateMapper extends BaseMapper<OaKnowledgeTemplate> {

    Page<OaKnowledgeTemplate> selectTemplatePage(Page<OaKnowledgeTemplate> page,
                                                 @Param("keyword") String keyword,
                                                 @Param("category") String category,
                                                 @Param("status") String status);

    List<OaKnowledgeTemplate> selectActiveList(@Param("category") String category);
}
