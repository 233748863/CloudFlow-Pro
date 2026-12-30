package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.KnowledgeDocument;
import com.cloudflow.oa.domain.vo.KnowledgeDocumentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Mapper
public interface KnowledgeDocumentMapper extends BaseMapper<KnowledgeDocument> {

    List<KnowledgeDocumentVO> selectPublishedForUser(@Param("userId") Long userId,
                                                   @Param("deptId") String deptId,
                                                   @Param("roleIds") Set<String> roleIds,
                                                   @Param("keyword") String keyword,
                                                   @Param("category") String category,
                                                   @Param("unreadOnly") Boolean unreadOnly);

    Page<KnowledgeDocument> selectMySubmissionsPage(Page<KnowledgeDocument> page,
                                                    @Param("submitterId") Long submitterId,
                                                    @Param("keyword") String keyword,
                                                    @Param("category") String category,
                                                    @Param("status") String status);

    Page<KnowledgeDocument> selectManagePage(Page<KnowledgeDocument> page,
                                             @Param("keyword") String keyword,
                                             @Param("category") String category,
                                             @Param("status") String status);

    int bindInstance(@Param("documentId") Long documentId,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("documentId") Long documentId,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("publishTime") LocalDateTime publishTime,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    int softDeleteDocument(@Param("tenantId") Long tenantId,
                           @Param("documentId") Long documentId,
                           @Param("version") Integer version,
                           @Param("nextVersion") Integer nextVersion,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int updateRollbackContent(@Param("documentId") Long documentId,
                              @Param("title") String title,
                              @Param("summary") String summary,
                              @Param("content") String content,
                              @Param("attachmentUrl") String attachmentUrl,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
