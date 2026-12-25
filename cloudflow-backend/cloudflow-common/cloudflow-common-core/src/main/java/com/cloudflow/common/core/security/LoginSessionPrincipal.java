package com.cloudflow.common.core.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 强类型 Redis 登录会话主体（全站唯一会话模型，替代弱类型 Map<String, Object> 会话存储）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoginSessionPrincipal implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Sa-Token Session 中存储当前会话主体的唯一键名 */
    public static final String SESSION_KEY = "cloudflow:loginUser";

    private Long userId;
    private Long tenantId;
    private Long ownerTenantId;
    private String tenantCode;
    private String tenantName;
    private Long deptId;
    private String deptName;
    private String username;
    private String nickName;
    private String avatar;
    private String email;
    private String phonenumber;
    private String sex;
    private String status;
    private Long userVersion;
    private Boolean forcePasswordChange;

    @Builder.Default
    private Set<String> roleKeys = new LinkedHashSet<>();

    @Builder.Default
    private Set<String> permissions = new LinkedHashSet<>();

    /** 数据权限范围（0=全部, 1=自定义部门, 2=本部门及以下, 3=本部门, 4=仅本人） */
    private Integer dataScope;

    @Builder.Default
    private List<Long> dsDeptIds = new ArrayList<>();

    private String token;
    private Long loginTime;
    private Long expireTime;
    private String ipaddr;
    private String loginLocation;
    private String browser;
    private String os;

    public LoginSessionPrincipal copy() {
        LoginSessionPrincipal clone = new LoginSessionPrincipal();
        clone.setUserId(this.userId);
        clone.setTenantId(this.tenantId);
        clone.setOwnerTenantId(this.ownerTenantId);
        clone.setTenantCode(this.tenantCode);
        clone.setTenantName(this.tenantName);
        clone.setDeptId(this.deptId);
        clone.setDeptName(this.deptName);
        clone.setUsername(this.username);
        clone.setNickName(this.nickName);
        clone.setAvatar(this.avatar);
        clone.setEmail(this.email);
        clone.setPhonenumber(this.phonenumber);
        clone.setSex(this.sex);
        clone.setStatus(this.status);
        clone.setUserVersion(this.userVersion);
        clone.setForcePasswordChange(this.forcePasswordChange);
        clone.setRoleKeys(this.roleKeys == null ? new LinkedHashSet<>() : new LinkedHashSet<>(this.roleKeys));
        clone.setPermissions(this.permissions == null ? new LinkedHashSet<>() : new LinkedHashSet<>(this.permissions));
        clone.setDataScope(this.dataScope);
        clone.setDsDeptIds(this.dsDeptIds == null ? new ArrayList<>() : new ArrayList<>(this.dsDeptIds));
        clone.setToken(this.token);
        clone.setLoginTime(this.loginTime);
        clone.setExpireTime(this.expireTime);
        clone.setIpaddr(this.ipaddr);
        clone.setLoginLocation(this.loginLocation);
        clone.setBrowser(this.browser);
        clone.setOs(this.os);
        return clone;
    }
}
