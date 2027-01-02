package com.cloudflow.auth.desktop.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Windows 桌面客户端发布记录视图对象 VO。
 */
@Data
public class DesktopReleaseVO {

    private Long releaseId;
    private Long tenantId;
    private String osType;
    private String arch;
    private String installerType;
    private Integer versionCode;
    private String versionName;
    private boolean forceUpdate;
    private Integer minSupportedVersionCode;
    private Long downloadFileId;
    private String downloadUrl;
    private String resolvedDownloadPath;
    private Long fileSizeBytes;
    private String packageSha256;
    private String updaterSignature;
    private String releaseNotes;
    private String status;
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
