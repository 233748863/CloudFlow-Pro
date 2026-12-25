package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.auth.domain.dto.AuthSessionLoginDTO;
import com.cloudflow.auth.domain.dto.AuthSessionTotpDTO;
import com.cloudflow.auth.domain.vo.AuthBootstrapVO;
import com.cloudflow.auth.domain.vo.AuthSessionLoginVO;
import com.cloudflow.auth.domain.vo.ProfileWorkspaceVO;
import com.cloudflow.auth.service.AuthSessionService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 统一认证、会话与个人中心单接口聚合控制器
 */
@RestController
@RequiredArgsConstructor
public class AuthSessionController {

    private final AuthSessionService authSessionService;

    @GetMapping("/bootstrap")
    @SaIgnore
    @RateLimiter(key = "auth:bootstrap", time = 60, count = 120, limitType = LimitType.IP)
    public R<AuthBootstrapVO> bootstrap(@RequestParam(value = "tenantCode", required = false) String tenantCode) {
        return R.ok(authSessionService.getBootstrap(tenantCode));
    }

    @PostMapping("/session/login")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:session:login", time = 60, count = 15, limitType = LimitType.IP,
            message = "登录尝试过于频繁，请稍后再试")
    public R<AuthSessionLoginVO> login(@RequestBody @Validated AuthSessionLoginDTO dto,
                                       HttpServletRequest request,
                                       HttpServletResponse response) {
        return R.ok(authSessionService.login(dto, request, response));
    }

    @PostMapping("/session/totp-verify")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:session:totp", time = 60, count = 15, limitType = LimitType.IP,
            message = "验证码尝试过于频繁，请稍后再试")
    public R<AuthSessionLoginVO> verifyTotp(@RequestBody @Validated AuthSessionTotpDTO dto,
                                            HttpServletRequest request,
                                            HttpServletResponse response) {
        return R.ok(authSessionService.verifyTotp(dto, request, response));
    }

    @PostMapping("/session/logout")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:auth:logout")
    @RateLimiter(key = "auth:session:logout", time = 60, count = 30, limitType = LimitType.IP)
    public R<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authSessionService.logout(request, response);
        return R.ok();
    }

    @GetMapping("/session/me")
    @SaCheckPermission("system:auth:info")
    public R<AuthSessionLoginVO> currentSession(HttpServletRequest request,
                                                HttpServletResponse response) {
        return R.ok(authSessionService.getCurrentSession(request, response));
    }

    @GetMapping("/profile/workspace")
    @SaCheckPermission("system:auth:info")
    public R<ProfileWorkspaceVO> profileWorkspace(HttpServletRequest request) {
        return R.ok(authSessionService.getProfileWorkspace(request));
    }
}
