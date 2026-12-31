package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.workflow.exception.WorkflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 加密密钥别名管理服务（供 HTTP 触发器与企微/钉钉/飞书群机器人 Webhook 按别名安全解析密钥，禁止在流程 DSL 中存储明文凭证）。
 */
@Slf4j
@Service
public class WorkflowSecretVaultService {

    private static final String ENC_PREFIX = "ENC:";
    private final String aesKey;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired(required = false)
    private SysConfigHelper sysConfigHelper;

    public WorkflowSecretVaultService(@Value("${cloudflow.encrypt.aes-key:${CLOUDFLOW_ENCRYPT_AES_KEY:}}") String aesKey) {
        this.aesKey = aesKey;
    }

    /**
     * 按密钥别名解析密文或环境变量配置。
     */
    public String resolveAlias(String alias) {
        if (alias == null || alias.isBlank()) {
            return null;
        }
        String cleanAlias = alias.trim();
        if (!cleanAlias.matches("[A-Za-z0-9_.-]{1,80}")) {
            throw WorkflowException.validationError("密钥别名格式非法: " + cleanAlias);
        }
        String raw = null;
        if (sysConfigHelper != null) {
            raw = sysConfigHelper.getTenantValue("wf.secret." + cleanAlias, null);
            if (raw == null || raw.isBlank()) {
                raw = sysConfigHelper.getGlobalValue("wf.secret." + cleanAlias, null);
            }
        }
        if (raw == null || raw.isBlank()) {
            String envKey = "WF_SECRET_" + cleanAlias.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "_");
            raw = System.getenv(envKey);
        }
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (raw.startsWith(ENC_PREFIX)) {
            return decrypt(raw.substring(ENC_PREFIX.length()));
        }
        return raw;
    }

    public String encrypt(String plain) {
        try {
            byte[] nonce = new byte[12];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(), new GCMParameterSpec(128, nonce));
            byte[] cipherBytes = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] combined = ByteBuffer.allocate(nonce.length + cipherBytes.length)
                    .put(nonce).put(cipherBytes).array();
            return ENC_PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (WorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            throw WorkflowException.invalidState("工作流密钥加密失败: " + ex.getMessage());
        }
    }

    public String decrypt(String encoded) {
        try {
            byte[] payload = Base64.getDecoder().decode(encoded);
            if (payload.length < 29) {
                throw new IllegalArgumentException("密文长度不足");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(128, payload, 0, 12));
            return new String(cipher.doFinal(payload, 12, payload.length - 12), StandardCharsets.UTF_8);
        } catch (WorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            throw WorkflowException.invalidState("工作流密钥解密失败，请检查 AES 密钥配置");
        }
    }

    private SecretKeySpec secretKey() {
        byte[] bytes = aesKey == null ? new byte[0] : aesKey.getBytes(StandardCharsets.UTF_8);
        if (bytes.length != 16 && bytes.length != 24 && bytes.length != 32) {
            throw WorkflowException.invalidState("需要配置 16/24/32 字节的 CLOUDFLOW_ENCRYPT_AES_KEY");
        }
        return new SecretKeySpec(bytes, "AES");
    }
}
