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
    DEFAULT
}
