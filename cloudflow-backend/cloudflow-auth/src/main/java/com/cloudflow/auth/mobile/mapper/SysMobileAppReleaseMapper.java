package com.cloudflow.auth.mobile.mapper;

import com.cloudflow.auth.mobile.entity.SysMobileAppRelease;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 私有化移动 App 版本发布 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysMobileAppReleaseMapper {

    SysMobileAppRelease selectLatestPublished(
            @Param("tenantId") Long tenantId,
            @Param("platform") String platform);

    List<SysMobileAppRelease> selectReleases(
            @Param("tenantId") Long tenantId,
            @Param("platform") String platform);

    int insertRelease(SysMobileAppRelease release);
}
