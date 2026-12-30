package com.cloudflow.auth.message;

import com.cloudflow.auth.domain.SysMessageChannel;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.mapper.SysMessageChannelMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.common.message.api.MessageReceiver;
import com.cloudflow.common.message.channel.ChannelSendContext;
import com.cloudflow.common.message.channel.ChannelSendResult;
import com.cloudflow.common.message.channel.ChannelTestContext;
import com.cloudflow.common.message.channel.ChannelTestResult;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.common.message.security.MessageSecretCipher;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmsChannelSenderTest {
    private static final String TEST_SECRET_KEY = "unit-test-message-secret-key-0123456789abcdef";

    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuthHeader = new AtomicReference<>();
    private final AtomicReference<String> lastSignatureHeader = new AtomicReference<>();
    private final AtomicReference<String> lastTimestampHeader = new AtomicReference<>();
    private final AtomicInteger responseStatus = new AtomicInteger(200);
    private final AtomicReference<String> responseBody = new AtomicReference<>("{\"code\":\"OK\",\"messageId\":\"sms-ok-1001\"}");

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/sms", (HttpExchange exchange) -> {
            byte[] requestBytes = exchange.getRequestBody().readAllBytes();
            lastBody.set(new String(requestBytes, StandardCharsets.UTF_8));
            lastAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            lastSignatureHeader.set(exchange.getRequestHeaders().getFirst("X-Cloudflow-Signature"));
            lastTimestampHeader.set(exchange.getRequestHeaders().getFirst("X-Cloudflow-Timestamp"));
            byte[] out = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(responseStatus.get(), out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/sms";
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void webhookDispatchVerifiesHmacSignatureAndAcceptsProviderId() throws Exception {
        MessageSecretCipher cipher = new MessageSecretCipher(TEST_SECRET_KEY);
        SysMessageChannel channel = buildChannel(cipher, "WEBHOOK", baseUrl, "demo-ak", "demo-secret-value");
        SmsChannelSender sender = buildSender(channel, null, cipher,
                new SmsEndpointPolicy("127.0.0.1", "127.0.0.1", true, true));

        assertEquals(MessageChannelType.SMS, sender.channelType());
        assertTrue(sender.implemented());

        ChannelSendContext context = ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .deliveryId(200L)
                .recordId(300L)
                .title("审批通知")
                .content("您的报销单已通过财务审批")
                .receiver(MessageReceiver.ofAddress("PHONE", "+86 138-0013-8000"))
                .params(Map.of("bizNo", "EXP-2026-001", "_deliveryChannelType", "SMS"))
                .build();

        ChannelSendResult result = sender.send(context);
        assertTrue(result.isSuccess());
        assertEquals("SENT", result.getOutcome());
        assertEquals("sms-ok-1001", result.getProviderMessageId());
        assertNotNull(lastBody.get());
        assertTrue(lastBody.get().contains("\"phone\":\"13800138000\""));
        assertFalse(lastBody.get().contains("_deliveryChannelType"));

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("demo-secret-value".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String expectedSig = HexFormat.of().formatHex(
                mac.doFinal((lastTimestampHeader.get() + "\n" + lastBody.get()).getBytes(StandardCharsets.UTF_8)));
        assertEquals(expectedSig, lastSignatureHeader.get());
    }

    @Test
    void aliyunAndTencentProtocolsSignAndParseSuccessResponses() {
        MessageSecretCipher cipher = new MessageSecretCipher(TEST_SECRET_KEY);
        SmsEndpointPolicy testPolicy = new SmsEndpointPolicy("127.0.0.1", "127.0.0.1", true, true);

        responseBody.set("{\"Code\":\"OK\",\"Message\":\"OK\",\"BizId\":\"aliyun-biz-8899\"}");
        SysMessageChannel aliyunChannel = buildChannel(cipher, "ALIYUN", baseUrl, "ali-key", "ali-secret");
        SmsChannelSender aliyunSender = buildSender(aliyunChannel, null, cipher, testPolicy);
        ChannelSendResult aliyunResult = aliyunSender.send(ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .title("验证码")
                .content("123456")
                .receiver(MessageReceiver.ofAddress("PHONE", "13912345678"))
                .params(Map.of("smsTemplateCode", "SMS_20001", "code", "123456"))
                .build());
        assertTrue(aliyunResult.isSuccess());
        assertEquals("aliyun-biz-8899", aliyunResult.getProviderMessageId());
        assertTrue(lastBody.get().contains("Action=SendSms"));
        assertTrue(lastBody.get().contains("Signature="));

        responseBody.set("{\"Response\":{\"SendStatusSet\":[{\"SerialNo\":\"tc-serial-7788\",\"Code\":\"Ok\"}]}}");
        SysMessageChannel tencentChannel = buildChannel(cipher, "TENCENT", baseUrl, "tc-id", "tc-secret");
        tencentChannel.setCallbackUrl("1400001234");
        SmsChannelSender tencentSender = buildSender(tencentChannel, null, cipher, testPolicy);
        ChannelSendResult tencentResult = tencentSender.send(ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .title("通知")
                .content("合同审批待办")
                .receiver(MessageReceiver.ofAddress("PHONE", "13912345678"))
                .params(Map.of("smsTemplateCode", "90012"))
                .build());
        assertTrue(tencentResult.isSuccess());
        assertEquals("tc-serial-7788", tencentResult.getProviderMessageId());
        assertNotNull(lastAuthHeader.get());
        assertTrue(lastAuthHeader.get().startsWith("TC3-HMAC-SHA256 Credential=tc-id/"));
    }

    @Test
    void userReceiverResolvesPhoneAndRejectsInvalidPhoneOrAuthFailure() {
        MessageSecretCipher cipher = new MessageSecretCipher(TEST_SECRET_KEY);
        SysMessageChannel channel = buildChannel(cipher, "WEBHOOK", baseUrl, "ak", "sk");
        SysUser user = new SysUser();
        user.setUserId(42L);
        user.setTenantId(100000L);
        user.setPhonenumber("13688889999");
        user.setStatus("0");
        user.setDeleted(0);
        SmsChannelSender sender = buildSender(channel, user, cipher,
                new SmsEndpointPolicy("127.0.0.1", "127.0.0.1", true, true));

        ChannelSendResult userResult = sender.send(ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .deliveryId(1L)
                .recordId(2L)
                .content("审批提醒")
                .receiver(MessageReceiver.ofUser(42L))
                .build());
        assertTrue(userResult.isSuccess());
        assertTrue(lastBody.get().contains("\"phone\":\"13688889999\""));

        ChannelSendResult badPhone = sender.send(ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .content("测试")
                .receiver(MessageReceiver.ofAddress("PHONE", "12345"))
                .build());
        assertFalse(badPhone.isSuccess());
        assertEquals("SMS_PHONE_INVALID", badPhone.getErrorMessage());

        responseStatus.set(401);
        ChannelSendResult authFail = sender.send(ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .content("测试")
                .receiver(MessageReceiver.ofAddress("PHONE", "13800138000"))
                .build());
        assertFalse(authFail.isSuccess());
        assertEquals("FAILED", authFail.getOutcome());
        assertEquals("SMS_AUTHENTICATION_FAILED", authFail.getErrorMessage());

        responseStatus.set(503);
        ChannelSendResult retryable = sender.send(ChannelSendContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .content("测试")
                .receiver(MessageReceiver.ofAddress("PHONE", "13800138000"))
                .build());
        assertEquals("RETRYABLE", retryable.getOutcome());
    }

    @Test
    void defaultEndpointPolicyBlocksLoopbackAndHttpAndTestChecksConnectivity() {
        SmsEndpointPolicy prodPolicy = new SmsEndpointPolicy("", "");
        assertThrows(IllegalArgumentException.class, () -> prodPolicy.verify("http://dysmsapi.aliyuncs.com/"));
        assertThrows(IllegalArgumentException.class, () -> prodPolicy.verify("https://127.0.0.1/sms"));
        assertThrows(IllegalArgumentException.class, () -> prodPolicy.verify("https://evil.example.com/sms"));

        MessageSecretCipher cipher = new MessageSecretCipher(TEST_SECRET_KEY);
        SysMessageChannel channel = buildChannel(cipher, "WEBHOOK", baseUrl, "ak", "sk");
        SmsChannelSender sender = buildSender(channel, null, cipher,
                new SmsEndpointPolicy("127.0.0.1", "127.0.0.1", true, true));
        ChannelTestResult probe = sender.test(ChannelTestContext.builder()
                .tenantId(100000L)
                .channelId(10L)
                .target("13800138000")
                .build());
        assertTrue(probe.isSuccess());
        assertTrue(probe.getMessage().contains("未发送业务短信"));
    }

    private static SysMessageChannel buildChannel(
            MessageSecretCipher cipher, String provider, String endpoint, String apiKey, String apiSecret) {
        SysMessageChannel channel = new SysMessageChannel();
        channel.setChannelId(10L);
        channel.setTenantId(100000L);
        channel.setChannelType("SMS");
        channel.setChannelCode("SMS_DEFAULT");
        channel.setChannelName("默认短信通道");
        channel.setProvider(provider);
        channel.setSignature("云流办公");
        channel.setApiKey(apiKey);
        channel.setApiSecretCipher(cipher.encrypt(apiSecret));
        channel.setEndpoint(endpoint);
        channel.setImplementedFlag(1);
        channel.setStatus("ENABLED");
        channel.setDeleted(0);
        return channel;
    }

    private static SmsChannelSender buildSender(
            SysMessageChannel channel,
            SysUser user,
            MessageSecretCipher cipher,
            SmsEndpointPolicy policy) {
        SysMessageChannelMapper channelMapper = (SysMessageChannelMapper) Proxy.newProxyInstance(
                SysMessageChannelMapper.class.getClassLoader(),
                new Class<?>[]{SysMessageChannelMapper.class},
                (proxy, method, args) -> "selectEnabledByIdAndType".equals(method.getName()) ? channel : null);
        SysUserMapper userMapper = (SysUserMapper) Proxy.newProxyInstance(
                SysUserMapper.class.getClassLoader(),
                new Class<?>[]{SysUserMapper.class},
                (proxy, method, args) -> "selectActiveByTenantAndId".equals(method.getName()) ? user : null);
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return new SmsChannelSender(channelMapper, userMapper, cipher, policy, client, Duration.ofSeconds(5));
    }
}
