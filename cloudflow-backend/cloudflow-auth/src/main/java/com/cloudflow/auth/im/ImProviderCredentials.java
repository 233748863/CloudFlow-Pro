package com.cloudflow.auth.im;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Locale;

/**
 * 跨平台企业通信应用凭据（支持企业微信、钉钉、飞书），统一做格式校验与脱敏。
 */
public record ImProviderCredentials(
        String imType,
        long tenantId,
        long configId,
        int version,
        String corpId,
        String agentId,
        @JsonIgnore String appKey,
        @JsonIgnore String appSecret,
        @JsonIgnore String callbackToken,
        @JsonIgnore String aesKey) {

    public ImProviderCredentials {
        imType = ImProviderTypes.normalize(imType);
        if (tenantId <= 0 || configId <= 0 || version < 0) {
            throw ImFailure.configuration();
        }
        if (ImProviderTypes.WECOM.equals(imType)) {
            if (corpId == null || !corpId.matches("[A-Za-z0-9_-]{1,100}")
                    || agentId == null || !agentId.matches("[1-9][0-9]{0,18}")
                    || appSecret == null || !appSecret.matches("[A-Za-z0-9_-]{1,1024}")) {
                throw ImFailure.configuration();
            }
            parsePositiveLong(agentId);
            if (callbackToken != null && !callbackToken.matches("[A-Za-z0-9]{1,32}")) {
                throw ImFailure.configuration();
            }
            validateBase64AesKey(aesKey);
        } else if (ImProviderTypes.DINGTALK.equals(imType)) {
            if (corpId == null || !corpId.matches("[A-Za-z0-9_-]{1,100}")
                    || agentId == null || !agentId.matches("[1-9][0-9]{0,18}")
                    || appKey == null || !appKey.matches("[A-Za-z0-9_.-]{1,256}")
                    || appSecret == null || !appSecret.matches("[A-Za-z0-9_.-]{1,1024}")) {
                throw ImFailure.configuration();
            }
            parsePositiveLong(agentId);
            if (callbackToken != null && !callbackToken.matches("[A-Za-z0-9_-]{1,64}")) {
                throw ImFailure.configuration();
            }
            validateBase64AesKey(aesKey);
        } else if (ImProviderTypes.FEISHU.equals(imType)) {
            String effectiveId = appKey != null && !appKey.isBlank() ? appKey : agentId;
            if (corpId == null || !corpId.matches("[A-Za-z0-9_.-]{1,100}")
                    || agentId == null || !agentId.matches("[A-Za-z0-9_.-]{1,100}")
                    || effectiveId == null || !effectiveId.matches("[A-Za-z0-9_.-]{1,256}")
                    || appSecret == null || !appSecret.matches("[A-Za-z0-9_.-]{1,1024}")) {
                throw ImFailure.configuration();
            }
            if (callbackToken != null && !callbackToken.matches("[A-Za-z0-9_-]{1,128}")) {
                throw ImFailure.configuration();
            }
            if (aesKey != null && !aesKey.matches("[A-Za-z0-9_+=/-]{1,128}")) {
                throw ImFailure.configuration();
            }
        }
    }

    public String effectiveAppId() {
        return appKey != null && !appKey.isBlank() ? appKey : agentId;
    }

    public long numericAgentId() {
        if (agentId != null && agentId.matches("[1-9][0-9]{0,18}")) {
            try {
                return Long.parseLong(agentId);
            } catch (NumberFormatException ignored) {
            }
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((imType + ":" + effectiveAppId()).getBytes(StandardCharsets.UTF_8));
            long hash = ByteBuffer.wrap(digest).getLong() & Long.MAX_VALUE;
            return hash == 0L ? 1L : hash;
        } catch (NoSuchAlgorithmException failure) {
            throw ImFailure.configuration();
        }
    }

    public String cacheKey() {
        if (ImProviderTypes.WECOM.equals(imType)) {
            return "cloudflow:im:token:" + tenantId + ":" + configId + ":" + version;
        }
        return "cloudflow:im:token:" + imType.toLowerCase(Locale.ROOT) + ":" + tenantId + ":" + configId + ":" + version;
    }

    public WeComCredentials toWeComCredentials() {
        if (!ImProviderTypes.WECOM.equals(imType)) {
            throw ImFailure.unsupported();
        }
        return new WeComCredentials(tenantId, configId, version, corpId, parsePositiveLong(agentId),
                appSecret, callbackToken, aesKey);
    }

    public void requireCallbackKeys() {
        if (ImProviderTypes.FEISHU.equals(imType)) {
            if (callbackToken == null) {
                throw ImFailure.configuration();
            }
            return;
        }
        if (callbackToken == null || aesKey == null) {
            throw ImFailure.configuration();
        }
    }

    private static long parsePositiveLong(String value) {
        try {
            long parsed = Long.parseLong(value);
            if (parsed <= 0) {
                throw ImFailure.configuration();
            }
            return parsed;
        } catch (NumberFormatException failure) {
            throw ImFailure.configuration();
        }
    }

    private static void validateBase64AesKey(String aesKey) {
        if (aesKey == null) {
            return;
        }
        if (!aesKey.matches("[A-Za-z0-9+/]{43}")) {
            throw ImFailure.configuration();
        }
        byte[] decoded = Base64.getDecoder().decode(aesKey + "=");
        if (decoded.length != 32 || !Base64.getEncoder().withoutPadding().encodeToString(decoded).equals(aesKey)) {
            throw ImFailure.configuration();
        }
    }

    @Override
    public String toString() {
        return "ImProviderCredentials[imType=" + imType + ", tenantId=" + tenantId
                + ", configId=" + configId + ", version=" + version + "]";
    }
}
