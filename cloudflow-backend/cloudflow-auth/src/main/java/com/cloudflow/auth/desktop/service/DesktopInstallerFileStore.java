package com.cloudflow.auth.desktop.service;

import com.cloudflow.auth.domain.SysFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/**
 * 桌面端安装包物理存储与 sys_file 登记抽象（便于与基础文件库解耦和单测验证）。
 */
public interface DesktopInstallerFileStore {

    String BIZ_TYPE_DESKTOP_INSTALLER = "DESKTOP_RELEASE_INSTALLER";

    /**
     * 分配受控相对路径与对应物理路径。
     */
    String allocateRelativePath(String extension);

    Path resolvePhysicalPath(String relativePath);

    SysFile registerInstallerFile(
            Long tenantId,
            String operator,
            String relativePath,
            DesktopInstallerInspection inspection);

    SysFile findInstallerFileById(Long fileId);

    InputStream openInstallerStream(SysFile sysFile) throws IOException;

    void deletePhysicalFileQuietly(String relativePath);

    Long findActiveTenantIdByCode(String tenantCode);
}
