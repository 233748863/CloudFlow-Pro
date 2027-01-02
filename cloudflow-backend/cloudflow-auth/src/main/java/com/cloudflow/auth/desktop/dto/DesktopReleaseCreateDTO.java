package com.cloudflow.auth.desktop.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发布 Windows 桌面客户端新版本入参 DTO。
 */
@Data
public class DesktopReleaseCreateDTO {

    @Size(max = 16, message = "CPU 架构长度不能超过 16 字符")
    private String arch;

    @NotBlank(message = "安装包形态不能为空")
    @Size(max = 16, message = "安装包形态长度不能超过 16 字符")
    private String installerType;

    @NotNull(message = "整数版本号不能为空")
    @Min(value = 1, message = "整数版本号必须大于等于 1")
    private Integer versionCode;

    @NotBlank(message = "展示版本号不能为空")
    @Size(max = 32, message = "展示版本号长度不能超过 32 字符")
    private String versionName;

    private Integer forceUpdateFlag;

    @Min(value = 1, message = "最低兼容版本号必须大于等于 1")
    private Integer minSupportedVersionCode;

    private Long downloadFileId;

    @Size(max = 500, message = "镜像下载地址不能超过 500 字符")
    private String downloadUrl;

    private Long fileSizeBytes;

    @Size(max = 64, message = "SHA-256 摘要长度不能超过 64 字符")
    private String packageSha256;

    @Size(max = 4096, message = "Minisign 签名长度不能超过 4096 字符")
    private String updaterSignature;

    @Size(max = 2000, message = "版本更新说明长度不能超过 2000 字符")
    private String releaseNotes;

    @Size(max = 16, message = "发布状态长度不能超过 16 字符")
    private String status;

    /** 仅超级管理员可发布为平台全局版本（tenant_id = 0）。 */
    private Boolean platformGlobalFlag;
}
