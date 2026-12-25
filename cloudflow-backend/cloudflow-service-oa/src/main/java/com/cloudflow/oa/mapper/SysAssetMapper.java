package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.SysAsset;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Mapper
public interface SysAssetMapper extends BaseMapper<SysAsset> {

    SysAsset selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    IPage<SysAsset> selectAssetPage(Page<SysAsset> page,
                                    @Param("tenantId") Long tenantId,
                                    @Param("query") SysAsset query);

    long countByCategoryId(@Param("categoryId") Long categoryId);

    List<SysAsset> selectActiveForStocktake(@Param("tenantId") Long tenantId,
                                            @Param("excludedStatuses") Collection<String> excludedStatuses,
                                            @Param("scopeDeptId") Long scopeDeptId,
                                            @Param("scopeCategoryId") Long scopeCategoryId);

    List<SysAsset> selectDueForDepreciation(@Param("tenantId") Long tenantId, @Param("dueDate") LocalDate dueDate);

    List<SysAsset> selectOutstandingByUser(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
}
