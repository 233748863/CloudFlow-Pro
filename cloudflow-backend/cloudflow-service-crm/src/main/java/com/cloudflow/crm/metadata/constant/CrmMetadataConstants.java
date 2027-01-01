package com.cloudflow.crm.metadata.constant;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * CRM 对象自定义字段元数据与可保存共享多视图常量定义。
 */
public final class CrmMetadataConstants {

    private CrmMetadataConstants() {
    }

    /** 单租户单对象有效自定义字段上限 */
    public static final int MAX_ACTIVE_FIELDS_PER_OBJECT = 50;

    /** 批量查询记录自定义字段值的单次最大记录数 */
    public static final int MAX_BATCH_RECORD_IDS = 200;

    /** 字段键名严格正则（小写字母开头，仅含小写字母/数字/下划线，长度 2~32） */
    public static final Pattern FIELD_KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,31}$");

    /** 标准字段名正则（字母开头，仅含字母/数字/下划线，长度 2~48） */
    public static final Pattern STANDARD_FIELD_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]{1,47}$");

    public static final String CUSTOM_FIELD_PREFIX = "cf.";

    public static final String OBJECT_LEAD = "LEAD";
    public static final String OBJECT_CUSTOMER = "CUSTOMER";
    public static final String OBJECT_CONTACT = "CONTACT";
    public static final String OBJECT_OPPORTUNITY = "OPPORTUNITY";
    public static final String OBJECT_TICKET = "TICKET";

    public static final Set<String> SUPPORTED_OBJECT_TYPES = Set.of(
            OBJECT_LEAD,
            OBJECT_CUSTOMER,
            OBJECT_CONTACT,
            OBJECT_OPPORTUNITY,
            OBJECT_TICKET
    );

    public static final String TYPE_TEXT = "TEXT";
    public static final String TYPE_TEXTAREA = "TEXTAREA";
    public static final String TYPE_NUMBER = "NUMBER";
    public static final String TYPE_CURRENCY = "CURRENCY";
    public static final String TYPE_DATE = "DATE";
    public static final String TYPE_SELECT = "SELECT";
    public static final String TYPE_MULTI_SELECT = "MULTI_SELECT";
    public static final String TYPE_BOOLEAN = "BOOLEAN";
    public static final String TYPE_USER_REF = "USER_REF";

    public static final Set<String> SUPPORTED_FIELD_TYPES = Set.of(
            TYPE_TEXT,
            TYPE_TEXTAREA,
            TYPE_NUMBER,
            TYPE_CURRENCY,
            TYPE_DATE,
            TYPE_SELECT,
            TYPE_MULTI_SELECT,
            TYPE_BOOLEAN,
            TYPE_USER_REF
    );

    public static final String OP_EQ = "EQ";
    public static final String OP_NEQ = "NEQ";
    public static final String OP_CONTAINS = "CONTAINS";
    public static final String OP_GT = "GT";
    public static final String OP_GTE = "GTE";
    public static final String OP_LT = "LT";
    public static final String OP_LTE = "LTE";
    public static final String OP_IN = "IN";
    public static final String OP_IS_EMPTY = "IS_EMPTY";

    public static final Set<String> SUPPORTED_OPERATORS = Set.of(
            OP_EQ,
            OP_NEQ,
            OP_CONTAINS,
            OP_GT,
            OP_GTE,
            OP_LT,
            OP_LTE,
            OP_IN,
            OP_IS_EMPTY
    );

    public static final String LOGIC_AND = "AND";
    public static final String LOGIC_OR = "OR";

    public static final String VIEW_TABLE = "TABLE";
    public static final String VIEW_KANBAN = "KANBAN";
    public static final String VIEW_GROUPED = "GROUPED";

    public static final Set<String> SUPPORTED_VIEW_TYPES = Set.of(
            VIEW_TABLE,
            VIEW_KANBAN,
            VIEW_GROUPED
    );

    public static final String SCOPE_PRIVATE = "PRIVATE";
    public static final String SCOPE_DEPT = "DEPT";
    public static final String SCOPE_TENANT = "TENANT";

    public static final Set<String> SUPPORTED_SHARE_SCOPES = Set.of(
            SCOPE_PRIVATE,
            SCOPE_DEPT,
            SCOPE_TENANT
    );

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";

    public static final Set<String> SUPPORTED_STATUSES = Set.of(
            STATUS_ACTIVE,
            STATUS_DISABLED
    );

    public static final String VALUE_COL_STR = "STR";
    public static final String VALUE_COL_NUM = "NUM";
    public static final String VALUE_COL_DATE = "DATE";
    public static final String VALUE_COL_BOOL = "BOOL";
    public static final String VALUE_COL_JSON = "JSON";

    public static final String PERM_FIELD_MANAGE = "crm:custom-field:manage";
    public static final String PERM_VIEW_MANAGE = "crm:view:manage";
    public static final String PERM_VIEW_SHARE = "crm:view:share";

    public static final String SOURCE_CUSTOM = "CUSTOM";
    public static final String SOURCE_STANDARD = "STANDARD";
}
