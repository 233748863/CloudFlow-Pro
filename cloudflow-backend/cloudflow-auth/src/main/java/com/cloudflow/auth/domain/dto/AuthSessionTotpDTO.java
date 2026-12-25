package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * TOTP 双因素二次验证入参（POST /auth/session/totp-verify）
 */
@Data
public class AuthSessionTotpDTO {

    @NotBlank(message = "验证会话已失效，请重新登录")
    private String tempToken;

    @NotBlank(message = "请输入6位动态验证码")
    @Pattern(regexp = "^\\d{6}$", message = "动态验证码必须为6位数字")
    private String code;
}
