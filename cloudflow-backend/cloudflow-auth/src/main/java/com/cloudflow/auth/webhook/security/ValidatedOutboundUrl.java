package com.cloudflow.auth.webhook.security;

import java.net.InetAddress;
import java.net.URI;

/**
 * 通过 SSRF 校验的出站目标 URL 结构。
 */
public record ValidatedOutboundUrl(URI uri, String host, int port, InetAddress primaryAddress) {
}
