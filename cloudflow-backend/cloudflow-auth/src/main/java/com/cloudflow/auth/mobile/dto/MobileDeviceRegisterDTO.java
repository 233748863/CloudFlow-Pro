package com.cloudflow.auth.mobile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 移动 App 设备推送令牌登记 DTO。
 */
@Data
public class MobileDeviceRegisterDTO {

    @NotBlank(message = "设备标识不能为空")
    @Size(max = 128, message = "设备标识长度不能超过128")
    private String deviceId;

    @NotBlank(message = "平台不能为空")
    private String platform;

    @Size(max = 128, message = "设备型号长度不能超过128")
    private String deviceModel;

    @Size(max = 32, message = "版本号长度不能超过32")
    private String appVersion;

    @Size(max = 32, message = "推送通道长度不能超过32")
    private String pushProvider;

    @Size(max = 512, message = "推送令牌长度不能超过512")
    private String pushToken;
}
