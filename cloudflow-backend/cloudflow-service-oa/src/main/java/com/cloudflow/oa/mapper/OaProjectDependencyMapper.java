package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectDependency;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaProjectDependencyMapper extends BaseMapper<OaProjectDependency> {

    OaProjectDependency selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countActiveByTaskId(@Param("taskId") Long taskId);
}
