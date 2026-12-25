package com.cloudflow.common.security.cookie;

import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * 认证 Cookie 与 Bearer Token 纯无状态常量与工具（Servlet / WebFlux 共享）。
 */
public final class AuthCookieConstants {

    public static final String AUTH_COOKIE_NAME = "Authorization";
    public static final String CSRF_COOKIE_NAME = "XSRF-TOKEN";
    public static final String CSRF_HEADER_NAME = "X-CSRF-Token";
    public static final String SAME_SITE = "Lax";

    private static final String BEARER_PREFIX = "Bearer ";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AuthCookieConstants() {
    }

    public static String unwrapBearerToken(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        return token.startsWith(BEARER_PREFIX) ? token.substring(BEARER_PREFIX.length()) : token;
    }

    public static String newCsrfToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
