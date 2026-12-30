package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaProjectDependency;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaProjectDependencyMapper extends BaseMapper<OaProjectDependency> {

    OaProjectDependency selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countActiveByTaskId(@Param("taskId") Long taskId);

    List<OaProjectDependency> selectActiveByProjectId(@Param("tenantId") Long tenantId,
                                                      @Param("projectId") Long projectId);

    int softDeleteByVersion(@Param("dependencyId") Long dependencyId,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
