package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbSpace;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识空间主表 Mapper。
 */
@Mapper
public interface OaKbSpaceMapper extends BaseMapper<OaKbSpace> {

    List<OaKbSpace> selectActiveByTenant(@Param("tenantId") Long tenantId);

    OaKbSpace selectByIdAndTenant(@Param("tenantId") Long tenantId,
                                  @Param("spaceId") Long spaceId);

    OaKbSpace selectByKeyAndTenant(@Param("tenantId") Long tenantId,
                                   @Param("spaceKey") String spaceKey);

    int updateSpaceWithOptimisticLock(@Param("space") OaKbSpace space,
                                      @Param("expectedVersion") Integer expectedVersion);

    int softDeleteSpace(@Param("tenantId") Long tenantId,
                        @Param("spaceId") Long spaceId,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") LocalDateTime updateTime);
}
