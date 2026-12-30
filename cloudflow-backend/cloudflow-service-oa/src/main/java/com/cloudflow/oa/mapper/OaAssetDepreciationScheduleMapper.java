package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaAssetDepreciationSchedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaAssetDepreciationScheduleMapper extends BaseMapper<OaAssetDepreciationSchedule> {
    OaAssetDepreciationSchedule selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    // 每行租户和资产编号均由已校验且加锁的资产提供，SQL已显式限定归属，无需再次解析补列。
    @InterceptorIgnore(tenantLine = "true")
    int insertPlanned(@Param("tenantId") Long tenantId, @Param("assetId") Long assetId,
                      @Param("periodsJson") String periodsJson,
                      @Param("actor") String actor, @Param("createdAt") LocalDateTime createdAt);

    // 显式按租户、资产、期次版本和未过账状态更新；任一期未命中时由服务回滚整份计划。
    @InterceptorIgnore(tenantLine = "true")
    int updateUnposted(@Param("tenantId") Long tenantId, @Param("assetId") Long assetId,
                       @Param("periodsJson") String periodsJson,
                       @Param("actor") String actor, @Param("updatedAt") LocalDateTime updatedAt);

    List<OaAssetDepreciationSchedule> selectByAssetId(@Param("tenantId") Long tenantId,
                                                      @Param("assetId") Long assetId);

    List<OaAssetDepreciationSchedule> selectPlanningByAssetId(@Param("tenantId") Long tenantId,
                                                              @Param("assetId") Long assetId);

    long countByAssetIdAndStatus(@Param("assetId") Long assetId,
                                 @Param("status") String status);

    int cancelPlannedByAssetId(@Param("tenantId") Long tenantId,
                               @Param("assetId") Long assetId,
                               @Param("updateTime") LocalDateTime updateTime,
                               @Param("updateBy") String updateBy);

    Page<OaAssetDepreciationSchedule> selectSchedulePage(Page<OaAssetDepreciationSchedule> page,
                                                         @Param("tenantId") Long tenantId,
                                                         @Param("assetId") Long assetId,
                                                         @Param("status") String status,
                                                         @Param("startDate") LocalDate startDate,
                                                         @Param("endDate") LocalDate endDate);
}
