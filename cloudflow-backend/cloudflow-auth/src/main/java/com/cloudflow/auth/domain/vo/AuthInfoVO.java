package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 当前登录用户信息与权限视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthInfoVO {
    private AuthUserProfileVO user;
    private List<String> roles;
    private List<String> permissions;
    private List<String> enabledFeatureFlags;
    private Boolean forcePasswordChange;
}
