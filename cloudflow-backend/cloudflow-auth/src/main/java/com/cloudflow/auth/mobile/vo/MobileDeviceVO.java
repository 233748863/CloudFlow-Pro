package com.cloudflow.auth.mobile.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 移动设备登记视图对象（令牌脱敏不回显明文）。
 */
@Data
public class MobileDeviceVO {

    private Long deviceRecordId;

    private String deviceId;

    private String platform;

    private String deviceModel;

    private String appVersion;

    private String pushProvider;

    private boolean pushTokenBound;

    private String status;

    private LocalDateTime lastActiveTime;
}
