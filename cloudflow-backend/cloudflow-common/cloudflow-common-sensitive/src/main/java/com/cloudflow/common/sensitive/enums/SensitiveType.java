package com.cloudflow.common.sensitive.enums;

/**
 * 脱敏类型。
 */
public enum SensitiveType {
    NONE,
    AUTO,
    SECRET,
    SECRET_LAST_FOUR,
    PHONE,
    EMAIL,
    ID_CARD,
    BANK_CARD,
    ADDRESS,
    DEFAULT;

    /**
     * 凭据类敏感字段对所有角色永久脱敏，禁止在业务解敏上下文中输出明文。
     */
    public boolean isCredential() {
        return this == SECRET || this == SECRET_LAST_FOUR;
    }
}
