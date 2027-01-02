package com.cloudflow.auth.mobile.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 移动 App 发布版本视图对象。
 */
@Data
public class MobileAppReleaseVO {

    private Long releaseId;

    private String platform;

    private Integer versionCode;

    private String versionName;

    private boolean forceUpdate;

    private Long downloadFileId;

    private String downloadUrl;

    private String releaseNotes;

    private String status;

    private LocalDateTime createTime;
}
