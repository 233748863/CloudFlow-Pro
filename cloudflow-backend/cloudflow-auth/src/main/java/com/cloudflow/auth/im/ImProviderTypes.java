package com.cloudflow.auth.im;

import com.cloudflow.common.message.constant.MessageChannelType;
import java.util.Locale;
import java.util.Set;

/**
 * 企业通信平台类型定义与统一校验。
 */
public final class ImProviderTypes {
    public static final String WECOM = "WECOM";
    public static final String DINGTALK = "DINGTALK";
    public static final String FEISHU = "FEISHU";
    public static final Set<String> SUPPORTED = Set.of(WECOM, DINGTALK, FEISHU);

    private ImProviderTypes() {
    }

    public static boolean isSupported(String imType) {
        return imType != null && SUPPORTED.contains(imType.trim().toUpperCase(Locale.ROOT));
    }

    public static String normalize(String imType) {
        if (imType == null) {
            throw ImFailure.unsupported();
        }
        String normalized = imType.trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED.contains(normalized)) {
            throw ImFailure.unsupported();
        }
        return normalized;
    }

    public static String displayName(String imType) {
        if (DINGTALK.equals(imType)) {
            return "钉钉";
        }
        if (FEISHU.equals(imType)) {
            return "飞书";
        }
        return "企业微信";
    }

    public static MessageChannelType channelType(String imType) {
        String normalized = normalize(imType);
        if (DINGTALK.equals(normalized)) {
            return MessageChannelType.DINGTALK;
        }
        if (FEISHU.equals(normalized)) {
            return MessageChannelType.FEISHU;
        }
        return MessageChannelType.WECOM;
    }
}
