package com.cloudflow.auth.desktop.vo;

import lombok.Data;

/**
 * 桌面端安装包上传响应 VO（自动计算 SHA-256 与精确字节数）。
 */
@Data
public class DesktopInstallerUploadVO {

    private Long fileId;
    private String fileName;
    private String installerType;
    private Long fileSizeBytes;
    private String packageSha256;
}
