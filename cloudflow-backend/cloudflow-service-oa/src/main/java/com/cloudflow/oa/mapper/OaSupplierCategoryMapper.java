package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSupplierCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaSupplierCategoryMapper extends BaseMapper<OaSupplierCategory> {
    OaSupplierCategory selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countActiveChildren(@Param("tenantId") Long tenantId, @Param("parentId") Long parentId);

    List<OaSupplierCategory> selectActiveByTenant(@Param("tenantId") Long tenantId);

    List<OaSupplierCategory> selectAllByTenant(@Param("tenantId") Long tenantId);

    int softDeleteWithVersion(@Param("categoryId") Long categoryId,
                              @Param("tenantId") Long tenantId,
                              @Param("version") Integer version,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
