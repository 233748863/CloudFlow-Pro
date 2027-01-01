package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbPageLink;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档双向引用链接索引表 Mapper。
 */
@Mapper
public interface OaKbPageLinkMapper extends BaseMapper<OaKbPageLink> {

    List<OaKbPageLink> selectOutboundLinks(@Param("tenantId") Long tenantId,
                                           @Param("sourcePageId") Long sourcePageId);

    List<OaKbPageLink> selectBacklinks(@Param("tenantId") Long tenantId,
                                       @Param("targetPageId") Long targetPageId);

    int deleteBySourcePageId(@Param("tenantId") Long tenantId,
                             @Param("sourcePageId") Long sourcePageId);

    int deleteByPageIds(@Param("tenantId") Long tenantId,
                        @Param("pageIds") List<Long> pageIds);

    int batchInsert(@Param("links") List<OaKbPageLink> links);
}
