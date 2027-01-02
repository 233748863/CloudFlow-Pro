package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 当前登录用户基础资料视图对象
 */
@Data
public class AuthUserProfileVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long userId;
    private String userName;
    private String nickName;
    private String email;
    private String phone;
    private String avatar;
    private String role;
    private Long deptId;
    private String deptName;
    private Long tenantId;
    private Long ownerTenantId;
    private String tenantCode;
    private String tenantName;
    private boolean platformAdmin;
    private boolean impersonatingTenant;
    private Long platformTenantId;
    private String platformTenantName;
    private String status;
    private boolean forcePasswordChange;
    private boolean totpEnabled;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
