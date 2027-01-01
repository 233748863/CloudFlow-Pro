package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.vo.KbSnippetVO;
import com.cloudflow.oa.kb.vo.KbSpaceCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识空间层级文档页表 Mapper。
 */
@Mapper
public interface OaKbPageMapper extends BaseMapper<OaKbPage> {

    List<OaKbPage> selectBySpaceId(@Param("tenantId") Long tenantId,
                                   @Param("spaceId") Long spaceId);

    OaKbPage selectByIdAndTenant(@Param("tenantId") Long tenantId,
                                 @Param("pageId") Long pageId);

    List<OaKbPage> selectByIdsAndTenant(@Param("tenantId") Long tenantId,
                                        @Param("pageIds") List<Long> pageIds);

    OaKbPage selectByLegacyDocId(@Param("tenantId") Long tenantId,
                                 @Param("legacyDocId") Long legacyDocId);

    List<OaKbPage> selectByTreePathPrefix(@Param("tenantId") Long tenantId,
                                          @Param("spaceId") Long spaceId,
                                          @Param("treePathPrefix") String treePathPrefix);

    Integer selectMaxSortNo(@Param("tenantId") Long tenantId,
                            @Param("spaceId") Long spaceId,
                            @Param("parentPageId") Long parentPageId);

    List<KbSpaceCountVO> countBySpaceIds(@Param("tenantId") Long tenantId,
                                         @Param("spaceIds") List<Long> spaceIds);

    int updateTreePath(@Param("tenantId") Long tenantId,
                       @Param("pageId") Long pageId,
                       @Param("treePath") String treePath,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    int updatePageWithOptimisticLock(@Param("page") OaKbPage page,
                                     @Param("expectedVersion") Integer expectedVersion);

    int updateTreeLocation(@Param("tenantId") Long tenantId,
                           @Param("pageId") Long pageId,
                           @Param("spaceId") Long spaceId,
                           @Param("parentPageId") Long parentPageId,
                           @Param("treePath") String treePath,
                           @Param("sortNo") Integer sortNo,
                           @Param("expectedVersion") Integer expectedVersion,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int updateDescendantTreePath(@Param("tenantId") Long tenantId,
                                 @Param("pageId") Long pageId,
                                 @Param("spaceId") Long spaceId,
                                 @Param("treePath") String treePath,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    int updatePermissionMode(@Param("tenantId") Long tenantId,
                             @Param("pageId") Long pageId,
                             @Param("permissionMode") String permissionMode,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    int softDeletePages(@Param("tenantId") Long tenantId,
                        @Param("pageIds") List<Long> pageIds,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    List<OaKbPage> searchPages(@Param("tenantId") Long tenantId,
                               @Param("spaceId") Long spaceId,
                               @Param("keyword") String keyword,
                               @Param("limit") Integer limit);

    List<KbSnippetVO> selectCrmSnippets(@Param("tenantId") Long tenantId,
                                        @Param("keyword") String keyword,
                                        @Param("limit") Integer limit);
}
