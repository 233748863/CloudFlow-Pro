package com.cloudflow.auth.webhook.security;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.security.MessageSecretCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Webhook 与自动化入站密钥加密封装，复用平台 AES-GCM MessageSecretCipher。
 * 严禁明文落库，密文统一带前缀版本标识 wh1:。
 */
@Component
@RequiredArgsConstructor
public class WebhookSecretHelper {

    private static final String CIPHER_PREFIX = "wh1:";

    private final MessageSecretCipher messageSecretCipher;

    public String encrypt(String plainSecret) {
        if (plainSecret == null || plainSecret.isBlank()) {
            throw new ServiceException("待加密密钥不能为空", 400);
        }
        return CIPHER_PREFIX + messageSecretCipher.encrypt(plainSecret.trim());
    }

    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) {
            return null;
        }
        String trimmed = cipherText.trim();
        if (!trimmed.startsWith(CIPHER_PREFIX)) {
            throw new ServiceException("密文格式不合法，禁止解析非受控密钥", 500);
        }
        return messageSecretCipher.decrypt(trimmed.substring(CIPHER_PREFIX.length()));
    }

    public String maskFromCipher(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) {
            return "";
        }
        try {
            String plain = decrypt(cipherText);
            return WebhookSignatureUtil.maskSecret(plain);
        } catch (RuntimeException ex) {
            return "whsec_****";
        }
    }
}
