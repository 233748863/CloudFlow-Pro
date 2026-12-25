package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 统一会话登录请求入参（POST /auth/session/login）
 */
@Data
public class AuthSessionLoginDTO {

    @NotBlank(message = "请选择所属企业")
    private String tenantCode;

    @NotBlank(message = "请输入登录账号")
    private String username;

    @NotBlank(message = "请输入登录密码")
    private String password;

    private String captchaToken;

    private String legalReleaseCode;
}
