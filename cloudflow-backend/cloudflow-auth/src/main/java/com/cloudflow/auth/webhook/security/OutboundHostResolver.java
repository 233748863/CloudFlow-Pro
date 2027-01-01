package com.cloudflow.auth.webhook.security;

import java.io.IOException;
import java.net.InetAddress;

/**
 * 主机 DNS 解析函数接口，便于单元测试注入模拟解析结果。
 */
@FunctionalInterface
public interface OutboundHostResolver {

    InetAddress[] resolve(String host) throws IOException;
}
