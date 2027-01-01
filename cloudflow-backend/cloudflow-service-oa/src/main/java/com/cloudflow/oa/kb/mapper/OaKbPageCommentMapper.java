package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbPageComment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档划词批注讨论表 Mapper。
 */
@Mapper
public interface OaKbPageCommentMapper extends BaseMapper<OaKbPageComment> {

    List<OaKbPageComment> selectByPageId(@Param("tenantId") Long tenantId,
                                         @Param("pageId") Long pageId);

    OaKbPageComment selectByIdAndTenant(@Param("tenantId") Long tenantId,
                                        @Param("commentId") Long commentId);

    int updateResolvedStatus(@Param("tenantId") Long tenantId,
                             @Param("commentId") Long commentId,
                             @Param("resolvedFlag") Integer resolvedFlag,
                             @Param("resolvedBy") Long resolvedBy,
                             @Param("resolvedTime") LocalDateTime resolvedTime,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    int softDeleteComment(@Param("tenantId") Long tenantId,
                          @Param("commentId") Long commentId,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);
}
