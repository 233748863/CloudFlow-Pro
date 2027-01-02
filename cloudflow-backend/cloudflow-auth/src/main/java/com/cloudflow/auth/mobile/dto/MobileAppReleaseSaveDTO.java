package com.cloudflow.auth.mobile.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 私有化移动 App 版本发布保存 DTO。
 */
@Data
public class MobileAppReleaseSaveDTO {

    @NotBlank(message = "平台不能为空")
    private String platform;

    @NotNull(message = "整数版本号不能为空")
    @Min(value = 1, message = "整数版本号须大于0")
    private Integer versionCode;

    @NotBlank(message = "展示版本号不能为空")
    @Size(max = 32, message = "展示版本号长度不能超过32")
    private String versionName;

    private Integer forceUpdateFlag;

    private Long downloadFileId;

    @Size(max = 500, message = "下载地址长度不能超过500")
    private String downloadUrl;

    @Size(max = 1000, message = "更新日志长度不能超过1000")
    private String releaseNotes;

    private String status;
}
