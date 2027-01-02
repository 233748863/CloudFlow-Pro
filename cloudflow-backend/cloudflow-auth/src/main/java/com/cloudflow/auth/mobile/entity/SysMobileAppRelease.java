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
 * 私有化移动 App 版本发布记录实体（V2-MOB-06）。
 */
@Data
@TableName("sys_mobile_app_release")
public class SysMobileAppRelease implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long releaseId;

    private Long tenantId;

    private String platform;

    private Integer versionCode;

    private String versionName;

    private Integer forceUpdateFlag;

    private Long downloadFileId;

    private String downloadUrl;

    private String releaseNotes;

    private String status;

    @TableLogic
    private Integer deleted;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
