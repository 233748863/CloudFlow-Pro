package com.cloudflow.auth.desktop.service;

import lombok.Getter;

import java.nio.file.Path;

/**
 * 桌面端安装包流式校验结果值对象。
 */
@Getter
public class DesktopInstallerInspection {

    private final String originalFileName;
    private final String extension;
    private final String installerType;
    private final long fileSizeBytes;
    private final String packageSha256;
    private final Path storedPath;

    public DesktopInstallerInspection(
            String originalFileName,
            String extension,
            String installerType,
            long fileSizeBytes,
            String packageSha256,
            Path storedPath) {
        this.originalFileName = originalFileName;
        this.extension = extension;
        this.installerType = installerType;
        this.fileSizeBytes = fileSizeBytes;
        this.packageSha256 = packageSha256;
        this.storedPath = storedPath;
    }
}
