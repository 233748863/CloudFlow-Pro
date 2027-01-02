package com.cloudflow.auth.mobile.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 独立移动 App 设备与推送令牌实体（V2-MOB-06）。
 */
@Data
@TableName("sys_mobile_device")
public class SysMobileDevice implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long deviceRecordId;

    private Long tenantId;

    private Long userId;

    private String deviceId;

    private String platform;

    private String deviceModel;

    private String appVersion;

    private String pushProvider;

    private String pushTokenCipher;

    private String status;

    private LocalDateTime lastActiveTime;

    @TableLogic
    private Integer deleted;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
