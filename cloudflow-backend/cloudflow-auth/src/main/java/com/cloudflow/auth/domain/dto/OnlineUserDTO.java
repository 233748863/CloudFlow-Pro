package com.cloudflow.auth.domain.dto;

import lombok.Data;

import java.util.Set;

/**
 * 在线用户视图对象（绝不暴露明文 Token，仅暴露服务端 SHA-256 会话指纹与掩码预览）。
 */
@Data
public class OnlineUserDTO {

    /** 服务端 SHA-256 会话标识（用于强制下线，非明文 Token） */
    private String sessionId;

    /** 脱敏令牌预览（前4位 + **** + 后4位） */
    private String tokenMask;

    /** 用户基础信息 */
    private Long userId;
    private String username;
    private String nickName;
    private Long deptId;
    private String deptName;
    private Long tenantId;
    private String avatar;
    private Set<String> roles;

    /** 登录时间与过期信息，统一使用时间戳便于前端本地格式化 */
    private Long loginTime;
    private Long expireTime;
    private Long remainingSeconds;

    /** 是否当前会话，用于前端禁用“强制下线自己” */
    private Boolean currentLogin;
}
