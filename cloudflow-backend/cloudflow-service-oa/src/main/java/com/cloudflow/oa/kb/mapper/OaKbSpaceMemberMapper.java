package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbSpaceMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 知识空间成员权限表 Mapper。
 */
@Mapper
public interface OaKbSpaceMemberMapper extends BaseMapper<OaKbSpaceMember> {

    List<OaKbSpaceMember> selectBySpaceId(@Param("tenantId") Long tenantId,
                                          @Param("spaceId") Long spaceId);

    List<OaKbSpaceMember> selectByTenantAndSpaceIds(@Param("tenantId") Long tenantId,
                                                    @Param("spaceIds") List<Long> spaceIds);

    int deleteBySpaceId(@Param("tenantId") Long tenantId,
                        @Param("spaceId") Long spaceId);

    int batchInsert(@Param("members") List<OaKbSpaceMember> members);
}
