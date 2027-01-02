package com.cloudflow.auth.desktop.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.cloudflow.auth.desktop.entity.SysDesktopRelease;
import com.cloudflow.auth.domain.SysFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 私有化 Windows 桌面客户端发布 Mapper（SQL 100% 归位 XML）。
 */
@Mapper
public interface SysDesktopReleaseMapper {

    @InterceptorIgnore(tenantLine = "true")
    SysDesktopRelease selectLatestPublished(
            @Param("tenantId") Long tenantId,
            @Param("osType") String osType,
            @Param("arch") String arch);

    @InterceptorIgnore(tenantLine = "true")
    SysDesktopRelease selectPublishedById(@Param("releaseId") Long releaseId);

    @InterceptorIgnore(tenantLine = "true")
    SysFile selectInstallerFileById(@Param("fileId") Long fileId);

    @InterceptorIgnore(tenantLine = "true")
    SysDesktopRelease selectByIdForTenant(
            @Param("releaseId") Long releaseId,
            @Param("tenantId") Long tenantId,
            @Param("allowGlobal") boolean allowGlobal);

    @InterceptorIgnore(tenantLine = "true")
    Integer selectMaxPublishedVersionCode(
            @Param("tenantId") Long tenantId,
            @Param("osType") String osType,
            @Param("arch") String arch);

    @InterceptorIgnore(tenantLine = "true")
    List<SysDesktopRelease> selectReleases(
            @Param("tenantId") Long tenantId,
            @Param("includeGlobal") boolean includeGlobal,
            @Param("arch") String arch,
            @Param("status") String status);

    @InterceptorIgnore(tenantLine = "true")
    int insertRelease(SysDesktopRelease release);

    @InterceptorIgnore(tenantLine = "true")
    int updateStatusWithOptimisticLock(
            @Param("releaseId") Long releaseId,
            @Param("tenantId") Long tenantId,
            @Param("status") String status,
            @Param("expectedVersion") Integer expectedVersion,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);
}
