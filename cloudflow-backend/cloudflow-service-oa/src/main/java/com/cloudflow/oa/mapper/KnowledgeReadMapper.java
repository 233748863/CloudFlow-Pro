package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.KnowledgeRead;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface KnowledgeReadMapper extends BaseMapper<KnowledgeRead> {

    List<KnowledgeRead> selectByDocumentId(@Param("documentId") Long documentId);

    Long countByDocumentAndUser(@Param("documentId") Long documentId, @Param("userId") Long userId);

    Long countByDocumentId(@Param("documentId") Long documentId);
}
