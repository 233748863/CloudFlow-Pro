package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaAssetCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaAssetCategoryMapper extends BaseMapper<OaAssetCategory> {

    OaAssetCategory selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countActiveChildren(@Param("parentId") Long parentId);

    List<OaAssetCategory> selectActiveByTenant(@Param("tenantId") Long tenantId);

    List<OaAssetCategory> selectAllByTenant(@Param("tenantId") Long tenantId);

    int softDeleteWithVersion(@Param("categoryId") Long categoryId,
                              @Param("tenantId") Long tenantId,
                              @Param("version") Integer version,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
