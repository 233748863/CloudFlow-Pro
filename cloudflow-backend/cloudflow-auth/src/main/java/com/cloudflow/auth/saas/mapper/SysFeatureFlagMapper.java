package com.cloudflow.auth.saas.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.saas.domain.SysFeatureFlag;
import com.cloudflow.auth.saas.domain.SysFeatureFlagOverride;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysFeatureFlagMapper extends BaseMapper<SysFeatureFlag> {

    List<SysFeatureFlag> selectAllActiveFlags();

    SysFeatureFlag selectByFlagKey(@Param("flagKey") String flagKey);

    List<SysFeatureFlagOverride> selectAllActiveOverrides();

    List<SysFeatureFlagOverride> selectOverridesByFlagKey(@Param("flagKey") String flagKey);

    SysFeatureFlagOverride selectOverride(@Param("flagKey") String flagKey, @Param("targetTenantId") Long targetTenantId);

    int upsertOverride(
            @Param("flagKey") String flagKey,
            @Param("targetTenantId") Long targetTenantId,
            @Param("overrideMode") String overrideMode,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") LocalDateTime now);

    int removeOverride(
            @Param("flagKey") String flagKey,
            @Param("targetTenantId") Long targetTenantId,
            @Param("operator") String operator,
            @Param("now") LocalDateTime now);

    List<TenantPackageBindingRow> selectTenantPackageBindings();

    record TenantPackageBindingRow(Long tenantId, String packageCode) {
    }
}
