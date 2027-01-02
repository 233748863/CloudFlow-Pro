package com.cloudflow.auth.desktop.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 私有化 Windows 桌面客户端版本发布实体（sys_desktop_release）。
 */
@Data
public class SysDesktopRelease {

    private Long releaseId;
    private Long tenantId;
    private String osType;
    private String arch;
    private String installerType;
    private Integer versionCode;
    private String versionName;
    private Integer forceUpdateFlag;
    private Integer minSupportedVersionCode;
    private Long downloadFileId;
    private String downloadUrl;
    private Long fileSizeBytes;
    private String packageSha256;
    private String updaterSignature;
    private String releaseNotes;
    private String status;
    private Integer deleted;
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
