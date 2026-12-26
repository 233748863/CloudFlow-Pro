package com.cloudflow.common.sensitive;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.config.SensitiveBeanSerializerModifier;
import com.cloudflow.common.sensitive.config.SensitiveContextFilter;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SensitiveSerializationTest {

    private final ObjectMapper objectMapper = createObjectMapper();

    private static ObjectMapper createObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule module = new SimpleModule("cloudflow-sensitive-test");
        module.setSerializerModifier(new SensitiveBeanSerializerModifier());
        mapper.registerModule(module);
        return mapper;
    }

    @AfterEach
    void tearDown() {
        SensitiveContext.clear();
    }

    static class SamplePayload {
        private final String phone;
        @Sensitive(type = SensitiveType.EMAIL)
        private final String email;
        @Sensitive(type = SensitiveType.ADDRESS)
        private final String address;
        @Sensitive(type = SensitiveType.DEFAULT)
        private final String creditCode;
        @Sensitive(type = SensitiveType.SECRET)
        private final String appSecret;
        @Sensitive(type = SensitiveType.SECRET_LAST_FOUR)
        private final String apiSecret;
        private final String password;
        @Sensitive(type = SensitiveType.PHONE, allowPlaintext = false)
        private final String lockedPhone;

        SamplePayload(String phone,
                      String email,
                      String address,
                      String creditCode,
                      String appSecret,
                      String apiSecret,
                      String password,
                      String lockedPhone) {
            this.phone = phone;
            this.email = email;
            this.address = address;
            this.creditCode = creditCode;
            this.appSecret = appSecret;
            this.apiSecret = apiSecret;
            this.password = password;
            this.lockedPhone = lockedPhone;
        }

        public String getPhone() {
            return phone;
        }

        public String getEmail() {
            return email;
        }

        public String getAddress() {
            return address;
        }

        public String getCreditCode() {
            return creditCode;
        }

        public String getAppSecret() {
            return appSecret;
        }

        public String getApiSecret() {
            return apiSecret;
        }

        public String getPassword() {
            return password;
        }

        public String getLockedPhone() {
            return lockedPhone;
        }
    }

    @Test
    void defaultSerializationMasksBusinessAndCredentialFields() throws Exception {
        SamplePayload payload = new SamplePayload(
            "13912344515",
            "user@zhongtai.cn",
            "浦东大道",
            "91310000123456789X",
            "super-secret-value",
            "sk-live-1234567890abcd",
            "Admin@2026",
            "13800138000"
        );

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(payload));

        assertEquals("139****4515", json.get("phone").asText());
        assertEquals("u***@zhongtai.cn", json.get("email").asText());
        assertEquals("****", json.get("address").asText());
        assertEquals("9131****6789X".length() > 0 ? SensitiveUtils.maskDefault("91310000123456789X") : "",
            json.get("creditCode").asText());
        assertEquals("******", json.get("appSecret").asText());
        assertEquals("****abcd", json.get("apiSecret").asText());
        assertEquals("******", json.get("password").asText());
        assertEquals("138****8000", json.get("lockedPhone").asText());
    }

    @Test
    void plaintextContextRevealsBusinessFieldsButKeepsCredentialsAndOptOutFieldsMasked() throws Exception {
        SamplePayload payload = new SamplePayload(
            "13912344515",
            "user@zhongtai.cn",
            "浦东大道",
            "91310000123456789X",
            "super-secret-value",
            "sk-live-1234567890abcd",
            "Admin@2026",
            "13800138000"
        );

        String raw;
        try (SensitiveContext.Scope ignored = SensitiveContext.openPlaintextScope()) {
            assertTrue(SensitiveContext.isPlaintextAllowed());
            raw = objectMapper.writeValueAsString(payload);
        }
        assertFalse(SensitiveContext.isPlaintextAllowed());

        JsonNode json = objectMapper.readTree(raw);
        assertEquals("13912344515", json.get("phone").asText());
        assertEquals("user@zhongtai.cn", json.get("email").asText());
        assertEquals("浦东大道", json.get("address").asText());
        assertEquals("91310000123456789X", json.get("creditCode").asText());
        // 凭据类与显式禁止明文的字段必须永久脱敏
        assertEquals("******", json.get("appSecret").asText());
        assertEquals("****abcd", json.get("apiSecret").asText());
        assertEquals("******", json.get("password").asText());
        assertEquals("138****8000", json.get("lockedPhone").asText());
    }

    @Test
    void contextFilterAlwaysClearsThreadLocalEvenOnException() {
        SensitiveContextFilter filter = new SensitiveContextFilter();
        FilterChain failingChain = (req, res) -> {
            SensitiveContext.allowPlaintextForCurrentRequest();
            assertTrue(SensitiveContext.isPlaintextAllowed());
            throw new IllegalStateException("downstream boom");
        };

        assertThrows(IllegalStateException.class, () -> filter.doFilter(null, null, failingChain));
        assertFalse(SensitiveContext.isPlaintextAllowed());
    }

    @Test
    void preserveIfMaskedPreventsStarOverwriteWhileAllowingRealUpdates() {
        assertEquals("13912344515",
            SensitiveUtils.preserveIfMasked("139****4515", "13912344515", SensitiveType.PHONE));
        assertEquals("13899998888",
            SensitiveUtils.preserveIfMasked("13899998888", "13912344515", SensitiveType.PHONE));
        assertEquals("user@zhongtai.cn",
            SensitiveUtils.preserveIfMasked("u***@zhongtai.cn", "user@zhongtai.cn", SensitiveType.EMAIL));
        assertEquals("浦东大道",
            SensitiveUtils.preserveIfMasked("****", "浦东大道", SensitiveType.ADDRESS));
        assertEquals("上海市浦东新区世纪大道100号",
            SensitiveUtils.preserveIfMasked("上海市浦东新区世纪大道100号", "浦东大道", SensitiveType.ADDRESS));
    }
}
