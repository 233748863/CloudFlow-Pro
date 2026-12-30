package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.KnowledgeDocVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface KnowledgeDocVersionMapper extends BaseMapper<KnowledgeDocVersion> {

    List<KnowledgeDocVersion> selectActiveByDocumentId(@Param("documentId") Long documentId);

    KnowledgeDocVersion selectByDocumentAndVersion(@Param("documentId") Long documentId,
                                                   @Param("versionNo") Integer versionNo);

    KnowledgeDocVersion selectLatestByDocumentId(@Param("documentId") Long documentId);
}
