package com.cloudflow.auth.desktop.vo;

import lombok.Data;

/**
 * Windows 桌面客户端检查更新结果 VO。
 */
@Data
public class DesktopReleaseCheckVO {

    private boolean hasUpdate;
    private boolean forceUpdate;
    private Integer currentVersionCode;
    private DesktopReleaseVO latest;
}
