package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbPagePermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档页面级自定义权限覆写表 Mapper。
 */
@Mapper
public interface OaKbPagePermissionMapper extends BaseMapper<OaKbPagePermission> {

    List<OaKbPagePermission> selectByPageId(@Param("tenantId") Long tenantId,
                                            @Param("pageId") Long pageId);

    List<OaKbPagePermission> selectByPageIds(@Param("tenantId") Long tenantId,
                                             @Param("pageIds") List<Long> pageIds);

    int deleteByPageId(@Param("tenantId") Long tenantId,
                       @Param("pageId") Long pageId);

    int batchInsert(@Param("permissions") List<OaKbPagePermission> permissions);
}
