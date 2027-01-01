package com.cloudflow.auth.webhook.security;

import com.cloudflow.common.core.exception.ServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.IDN;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;
import java.util.Set;

/**
 * 出站 HTTP/Webhook SSRF 防护校验器。
 * 强制校验协议、主机名及 DNS 解析后的全部 IPv4/IPv6 地址，阻断回环、私网、链路本地、云元数据与非法主机。
 */
@Component
public class SafeOutboundUrlValidator {

    private static final int MAX_URL_LENGTH = 512;
    private static final Set<String> FORBIDDEN_HOSTS = Set.of(
            "localhost",
            "localhost.localdomain",
            "metadata.google.internal",
            "metadata.goog",
            "instance-data"
    );

    private final boolean allowHttp;
    private final boolean allowPrivateNetwork;
    private final OutboundHostResolver hostResolver;

    @Autowired
    public SafeOutboundUrlValidator(
            @Value("${cloudflow.webhook.allow-http:false}") boolean allowHttp,
            @Value("${cloudflow.webhook.allow-private-network:false}") boolean allowPrivateNetwork) {
        this(allowHttp, allowPrivateNetwork, InetAddress::getAllByName);
    }

    public SafeOutboundUrlValidator(boolean allowHttp, boolean allowPrivateNetwork, OutboundHostResolver hostResolver) {
        this.allowHttp = allowHttp;
        this.allowPrivateNetwork = allowPrivateNetwork;
        this.hostResolver = hostResolver == null ? InetAddress::getAllByName : hostResolver;
    }

    /**
     * 校验出站目标 URL 并返回安全解析结果。
     */
    public ValidatedOutboundUrl validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new ServiceException("目标 URL 不能为空", 400);
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > MAX_URL_LENGTH) {
            throw new ServiceException("目标 URL 长度不能超过 512 个字符", 400);
        }
        if (trimmed.codePoints().anyMatch(cp -> cp <= 32 || cp == 127)) {
            throw new ServiceException("目标 URL 包含非法控制字符或空白字符", 400);
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new ServiceException("目标 URL 格式非法", 400);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        boolean schemeValid = "https".equals(scheme) || (allowHttp && "http".equals(scheme));
        if (!schemeValid) {
            throw new ServiceException("出站目标 URL 仅允许使用 HTTPS 协议", 400);
        }
        if (uri.getRawUserInfo() != null) {
            throw new ServiceException("出站目标 URL 禁止携带用户认证信息", 400);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new ServiceException("目标 URL 缺少合法主机名", 400);
        }
        int port = uri.getPort();
        if (port == 0 || port > 65535) {
            throw new ServiceException("目标 URL 端口超出合法范围", 400);
        }
        String rawHost = stripIpv6Brackets(uri.getHost());
        String normalizedHost = normalizeHost(rawHost);
        if (!allowPrivateNetwork && isForbiddenHostName(normalizedHost)) {
            throw new ServiceException("SSRF 防护拦截：禁止访问本地或云元数据主机 " + normalizedHost, 400);
        }

        InetAddress[] resolvedAddresses;
        try {
            resolvedAddresses = hostResolver.resolve(normalizedHost);
        } catch (IOException ex) {
            throw new ServiceException("目标主机 DNS 解析失败，已拒绝请求: " + normalizedHost, 400);
        }
        if (resolvedAddresses == null || resolvedAddresses.length == 0) {
            throw new ServiceException("目标主机未解析到任何有效 IP 地址", 400);
        }
        for (InetAddress address : resolvedAddresses) {
            if (!allowPrivateNetwork && isRestrictedAddress(address)) {
                throw new ServiceException("SSRF 防护拦截：目标地址解析到受限内网或本机 IP", 400);
            }
        }
        int effectivePort = port == -1 ? ("https".equals(scheme) ? 443 : 80) : port;
        return new ValidatedOutboundUrl(uri, normalizedHost, effectivePort, resolvedAddresses[0]);
    }

    /**
     * 判断 IP 地址是否属于禁止外调的环回/私网/链路本地/云元数据/组播/保留网段。
     */
    public static boolean isRestrictedAddress(InetAddress address) {
        if (address == null) {
            return true;
        }
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] raw = address.getAddress();
        if (address instanceof Inet4Address || raw.length == 4) {
            return isRestrictedIpv4Bytes(raw, 0);
        }
        if (address instanceof Inet6Address || raw.length == 16) {
            int first = raw[0] & 0xFF;
            int second = raw[1] & 0xFF;
            // IPv6 唯一本地地址 fc00::/7
            if ((first & 0xFE) == 0xFC) {
                return true;
            }
            // IPv6 链路本地 fe80::/10
            if (first == 0xFE && (second & 0xC0) == 0x80) {
                return true;
            }
            // IPv6 站点本地 fec0::/10 (已废弃但仍须拦截)
            if (first == 0xFE && (second & 0xC0) == 0xC0) {
                return true;
            }
            // IPv4 映射 IPv6 地址 ::ffff:a.b.c.d 或 ::a.b.c.d
            boolean prefixZero = true;
            for (int i = 0; i < 10; i++) {
                if (raw[i] != 0) {
                    prefixZero = false;
                    break;
                }
            }
            boolean isIpv4Mapped = prefixZero && (raw[10] == (byte) 0xFF && raw[11] == (byte) 0xFF);
            boolean isIpv4Compatible = prefixZero && raw[10] == 0 && raw[11] == 0;
            if ((isIpv4Mapped || isIpv4Compatible) && isRestrictedIpv4Bytes(raw, 12)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRestrictedIpv4Bytes(byte[] bytes, int offset) {
        int b0 = bytes[offset] & 0xFF;
        int b1 = bytes[offset + 1] & 0xFF;
        int b2 = bytes[offset + 2] & 0xFF;
        // 0.0.0.0/8 本网络
        if (b0 == 0) {
            return true;
        }
        // 10.0.0.0/8 RFC1918
        if (b0 == 10) {
            return true;
        }
        // 100.64.0.0/10 运营商级 NAT (RFC6598)
        if (b0 == 100 && b1 >= 64 && b1 <= 127) {
            return true;
        }
        // 127.0.0.0/8 回环
        if (b0 == 127) {
            return true;
        }
        // 169.254.0.0/16 链路本地与云元数据 169.254.169.254
        if (b0 == 169 && b1 == 254) {
            return true;
        }
        // 172.16.0.0/12 RFC1918
        if (b0 == 172 && b1 >= 16 && b1 <= 31) {
            return true;
        }
        // 192.0.0.0/24 与 192.0.2.0/24
        if (b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2)) {
            return true;
        }
        // 192.168.0.0/16 RFC1918
        if (b0 == 192 && b1 == 168) {
            return true;
        }
        // 198.18.0.0/15 基准测试保留地址
        if (b0 == 198 && (b1 == 18 || b1 == 19)) {
            return true;
        }
        // 224.0.0.0/4 组播及 240.0.0.0/4 保留地址
        if (b0 >= 224) {
            return true;
        }
        return false;
    }

    private static boolean isForbiddenHostName(String host) {
        if (FORBIDDEN_HOSTS.contains(host)) {
            return true;
        }
        return host.endsWith(".localhost")
                || host.endsWith(".local")
                || host.endsWith(".internal")
                || host.endsWith(".arpa");
    }

    private static String stripIpv6Brackets(String host) {
        if (host.startsWith("[") && host.endsWith("]") && host.length() > 2) {
            return host.substring(1, host.length() - 1);
        }
        return host;
    }

    private static String normalizeHost(String host) {
        if (host == null || host.isBlank() || host.length() > 253
                || host.contains("/") || host.contains("@") || host.endsWith(".")) {
            throw new ServiceException("目标 URL 主机名非法", 400);
        }
        // IPv6 字面量直接转小写返回
        if (host.contains(":")) {
            return host.toLowerCase(Locale.ROOT);
        }
        try {
            return IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ex) {
            throw new ServiceException("目标 URL 主机名编码非法", 400);
        }
    }
}
