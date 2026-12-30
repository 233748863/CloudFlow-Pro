package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaProjectMemberMapper extends BaseMapper<OaProjectMember> {

    List<OaProjectMember> selectActiveByProjectId(@Param("tenantId") Long tenantId,
                                                  @Param("projectId") Long projectId);
}
