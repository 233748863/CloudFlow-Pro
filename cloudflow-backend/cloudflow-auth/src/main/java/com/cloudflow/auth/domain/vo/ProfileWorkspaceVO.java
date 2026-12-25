package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 个人中心工作台单接口聚合视图（基本资料 + TOTP + 企微绑定概览 + OAuth 授权概览）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileWorkspaceVO {
    private AuthUserProfileVO profile;
    private TotpStatusVO totp;
    private Boolean imConfigured;
    private Boolean imBound;
    private String imExternalUserId;
    private String imDisplayName;
    private Long activeOauthGrantCount;
}
