package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录令牌与二次校验响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginTokenVO {
    private String token;
    private Boolean forcePasswordChange;
    private Boolean requiresTotp;
    private String tempToken;
    private String userEmailMasked;
}
