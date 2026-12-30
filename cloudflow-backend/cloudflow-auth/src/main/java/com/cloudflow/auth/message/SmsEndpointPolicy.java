package com.cloudflow.auth.message;

import java.io.IOException;
import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 短信网关出站端点安全策略：默认仅允许 HTTPS 官方短信域名或显式白名单主机，阻断内网与环回地址 SSRF。
 */
@Component
public class SmsEndpointPolicy {
    private static final Set<String> DEFAULT_OFFICIAL_HOSTS = Set.of(
            "dysmsapi.aliyuncs.com",
            "sms.tencentcloudapi.com"
    );

    private final Set<String> hosts;
    private final Set<String> addresses;
    private final boolean allowHttp;
    private final boolean allowPrivateNetwork;

    @Autowired
    public SmsEndpointPolicy(
            @Value("${cloudflow.message.sms.allowed-hosts:}") String allowedHosts,
            @Value("${cloudflow.message.sms.allowed-addresses:}") String allowedAddresses) {
        this(allowedHosts, allowedAddresses, false, false);
    }

    SmsEndpointPolicy(String allowedHosts, String allowedAddresses, boolean allowHttp, boolean allowPrivateNetwork) {
        Set<String> configuredHosts = new HashSet<>(DEFAULT_OFFICIAL_HOSTS);
        for (String item : values(allowedHosts)) {
            configuredHosts.add(normalizeHost(item));
        }
        this.hosts = Set.copyOf(configuredHosts);
        this.addresses = Set.copyOf(values(allowedAddresses));
        this.allowHttp = allowHttp;
        this.allowPrivateNetwork = allowPrivateNetwork;
    }

    public VerifiedEndpoint verify(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank() || rawUrl.length() > 1000
                || rawUrl.codePoints().anyMatch(character -> character <= 32 || character == 127)) {
            throw new IllegalArgumentException("SMS_ENDPOINT_INVALID");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException("SMS_ENDPOINT_INVALID");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        boolean validScheme = "https".equals(scheme) || (allowHttp && "http".equals(scheme));
        if (!validScheme || uri.getHost() == null || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null || uri.getRawQuery() != null
                || !uri.normalize().equals(uri)) {
            throw new IllegalArgumentException("SMS_ENDPOINT_NOT_ALLOWED");
        }
        String host = normalizeHost(uri.getHost());
        if (!hosts.contains(host)) {
            throw new IllegalArgumentException("SMS_ENDPOINT_NOT_ALLOWED");
        }
        int port = uri.getPort();
        if (port == 0 || port > 65535) {
            throw new IllegalArgumentException("SMS_ENDPOINT_NOT_ALLOWED");
        }
        int effectivePort = port == -1 ? ("https".equals(scheme) ? 443 : 80) : port;
        if ("https".equals(scheme) && port != -1 && port != 443 && !allowPrivateNetwork) {
            throw new IllegalArgumentException("SMS_ENDPOINT_NOT_ALLOWED");
        }
        try {
            InetAddress[] resolved = InetAddress.getAllByName(host);
            if (resolved.length == 0) {
                throw new IllegalArgumentException("SMS_DNS_UNAVAILABLE");
            }
            for (InetAddress address : resolved) {
                if (!addresses.isEmpty()) {
                    if (!addresses.contains(address.getHostAddress())) {
                        throw new IllegalArgumentException("SMS_ADDRESS_NOT_ALLOWED");
                    }
                } else if (!allowPrivateNetwork && isRestrictedAddress(address)) {
                    throw new IllegalArgumentException("SMS_ADDRESS_NOT_ALLOWED");
                }
            }
            return new VerifiedEndpoint(uri, host, effectivePort, resolved[0]);
        } catch (IOException failure) {
            throw new IllegalArgumentException("SMS_DNS_UNAVAILABLE");
        }
    }

    private static boolean isRestrictedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] raw = address.getAddress();
        if (raw.length == 4) {
            int first = raw[0] & 0xFF;
            int second = raw[1] & 0xFF;
            if (first == 0 || first == 100 && (second >= 64 && second <= 127)) {
                return true;
            }
        } else if (raw.length == 16) {
            int first = raw[0] & 0xFF;
            if ((first & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private static List<String> values(String input) {
        if (input == null) {
            return List.of();
        }
        return Arrays.stream(input.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toList());
    }

    private static String normalizeHost(String value) {
        if (value == null || value.isBlank() || value.length() > 253
                || value.chars().anyMatch(character -> character <= 32 || character == 127)
                || value.contains(":") || value.contains("/") || value.contains("@") || value.endsWith(".")) {
            throw new IllegalArgumentException("SMS_HOST_INVALID");
        }
        return IDN.toASCII(value, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
    }

    public record VerifiedEndpoint(URI uri, String host, int port, InetAddress address) {
        @Override
        public String toString() {
            return "SmsEndpointPolicy.VerifiedEndpoint[host=" + host + ", port=" + port + "]";
        }
    }
}
