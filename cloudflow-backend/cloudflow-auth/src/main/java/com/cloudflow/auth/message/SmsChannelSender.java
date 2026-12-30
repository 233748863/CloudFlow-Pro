package com.cloudflow.auth.message;

import com.cloudflow.auth.domain.SysMessageChannel;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.mapper.SysMessageChannelMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.common.message.channel.ChannelSendContext;
import com.cloudflow.common.message.channel.ChannelSendResult;
import com.cloudflow.common.message.channel.ChannelTestContext;
import com.cloudflow.common.message.channel.ChannelTestResult;
import com.cloudflow.common.message.channel.MessageChannelSender;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.common.message.security.MessageSecretCipher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

/**
 * 短信消息通道发送器：支持阿里云短信、腾讯云短信与标准签名 HTTP Webhook 短信网关。
 */
@Component
public class SmsChannelSender implements MessageChannelSender {
    private static final int MAX_RESPONSE_BYTES = 256 * 1024;
    private static final String DEFAULT_ALIYUN_ENDPOINT = "https://dysmsapi.aliyuncs.com/";
    private static final String DEFAULT_TENCENT_ENDPOINT = "https://sms.tencentcloudapi.com/";
    private static final DateTimeFormatter ISO_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter UTC_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .withZone(ZoneOffset.UTC);

    private final SysMessageChannelMapper channels;
    private final SysUserMapper users;
    private final MessageSecretCipher cipher;
    private final SmsEndpointPolicy endpointPolicy;
    private final HttpClient httpClient;
    private final ObjectMapper json;
    private final Duration timeout;

    @Autowired
    public SmsChannelSender(
            SysMessageChannelMapper channels,
            SysUserMapper users,
            MessageSecretCipher cipher,
            SmsEndpointPolicy endpointPolicy) {
        this(channels, users, cipher, endpointPolicy, directHttpClient(), Duration.ofSeconds(10));
    }

    SmsChannelSender(
            SysMessageChannelMapper channels,
            SysUserMapper users,
            MessageSecretCipher cipher,
            SmsEndpointPolicy endpointPolicy,
            HttpClient httpClient,
            Duration timeout) {
        this.channels = channels;
        this.users = users;
        this.cipher = cipher;
        this.endpointPolicy = endpointPolicy;
        this.httpClient = httpClient;
        this.timeout = timeout;
        this.json = new ObjectMapper();
    }

    @Override
    public MessageChannelType channelType() {
        return MessageChannelType.SMS;
    }

    @Override
    public boolean implemented() {
        return true;
    }

    @Override
    public ChannelSendResult send(ChannelSendContext context) {
        if (context != null && context.getDeliveryId() != null
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("SMS事务边界无效");
        }
        PreparedDispatch dispatch;
        try {
            if (context == null || context.getTenantId() == null || context.getChannelId() == null) {
                return ChannelSendResult.failed("SMS_CONFIGURATION_INVALID");
            }
            SysMessageChannel channel = loadEnabledChannel(context.getTenantId(), context.getChannelId());
            String phone = resolvePhone(context);
            String content = normalizeContent(context.getContent());
            String provider = normalizeProvider(channel.getProvider());
            String endpointUrl = resolveEndpoint(provider, channel.getEndpoint());
            SmsEndpointPolicy.VerifiedEndpoint verified = endpointPolicy.verify(endpointUrl);
            String apiKey = requireText(channel.getApiKey(), "SMS_CREDENTIALS_REQUIRED", 256);
            String apiSecret = decryptSecret(channel.getApiSecretCipher());
            String signature = requireText(channel.getSignature(), "SMS_SIGNATURE_REQUIRED", 64);
            dispatch = new PreparedDispatch(channel, provider, verified, apiKey, apiSecret, signature, phone, content);
        } catch (IllegalArgumentException failure) {
            return ChannelSendResult.failed(safeFailureCode(failure.getMessage(), "SMS_CONFIGURATION_INVALID"));
        } catch (RuntimeException failure) {
            return ChannelSendResult.failed("SMS_CONFIGURATION_INVALID");
        }

        return executeDispatch(dispatch, context);
    }

    @Override
    public ChannelTestResult test(ChannelTestContext context) {
        try {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                throw new IllegalStateException("SMS事务边界无效");
            }
            if (context == null || context.getTenantId() == null || context.getChannelId() == null) {
                throw new IllegalArgumentException("SMS_CONFIGURATION_INVALID");
            }
            SysMessageChannel channel = loadEnabledChannel(context.getTenantId(), context.getChannelId());
            String provider = normalizeProvider(channel.getProvider());
            String endpointUrl = resolveEndpoint(provider, channel.getEndpoint());
            SmsEndpointPolicy.VerifiedEndpoint verified = endpointPolicy.verify(endpointUrl);
            requireText(channel.getApiKey(), "SMS_CREDENTIALS_REQUIRED", 256);
            decryptSecret(channel.getApiSecretCipher());
            requireText(channel.getSignature(), "SMS_SIGNATURE_REQUIRED", 64);
            if (StringUtils.hasText(context.getTarget())) {
                normalizePhone(context.getTarget());
            }
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(verified.address(), verified.port()), 5000);
            }
            return ChannelTestResult.builder()
                    .success(true)
                    .message("短信通道配置与连通性校验通过；未发送业务短信")
                    .build();
        } catch (Exception failure) {
            return ChannelTestResult.builder()
                    .success(false)
                    .message("短信通道校验失败，请核对启用状态、签名、密钥、端点白名单及网络连通性")
                    .build();
        }
    }

    public static String normalizePhone(String rawPhone) {
        if (!StringUtils.hasText(rawPhone)) {
            throw new IllegalArgumentException("SMS_PHONE_INVALID");
        }
        String compact = rawPhone.trim().replaceAll("[\\s-]+", "");
        if (compact.matches("^1[3-9]\\d{9}$")) {
            return compact;
        }
        if (compact.matches("^\\+?861[3-9]\\d{9}$")) {
            return compact.substring(compact.length() - 11);
        }
        if (compact.matches("^\\+[1-9]\\d{6,14}$")) {
            return compact;
        }
        throw new IllegalArgumentException("SMS_PHONE_INVALID");
    }

    private ChannelSendResult executeDispatch(PreparedDispatch dispatch, ChannelSendContext context) {
        HttpRequest request;
        try {
            if ("ALIYUN".equals(dispatch.provider())) {
                request = buildAliyunRequest(dispatch, context);
            } else if ("TENCENT".equals(dispatch.provider())) {
                request = buildTencentRequest(dispatch, context);
            } else {
                request = buildWebhookRequest(dispatch, context);
            }
        } catch (RuntimeException | GeneralSecurityException | IOException failure) {
            return ChannelSendResult.failed("SMS_CONFIGURATION_INVALID");
        }

        CompletableFuture<HttpResponse<byte[]>> pending = null;
        boolean submitted = false;
        try {
            submitted = true;
            pending = httpClient.sendAsync(request, responseInfo -> new BoundedBodySubscriber());
            HttpResponse<byte[]> response = pending.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
            int status = response.statusCode();
            String body = new String(response.body(), StandardCharsets.UTF_8);
            if (status == 401 || status == 403) {
                return ChannelSendResult.failed("SMS_AUTHENTICATION_FAILED");
            }
            if (status >= 500 || status == 429) {
                return ChannelSendResult.retryable("SMS_PROVIDER_UNAVAILABLE_" + status);
            }
            if (status < 200 || status >= 300) {
                return ChannelSendResult.failed("SMS_REJECTED_" + status);
            }
            return parseProviderResponse(dispatch.provider(), body);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            return ChannelSendResult.unknown("SMS_OUTCOME_UNKNOWN");
        } catch (TimeoutException | ExecutionException failure) {
            return submitted ? ChannelSendResult.unknown("SMS_OUTCOME_UNKNOWN")
                    : ChannelSendResult.retryable("SMS_CONNECT_FAILED");
        } catch (RuntimeException failure) {
            return ChannelSendResult.unknown("SMS_OUTCOME_UNKNOWN");
        } finally {
            if (pending != null && !pending.isDone()) {
                pending.cancel(true);
            }
        }
    }

    private HttpRequest buildWebhookRequest(PreparedDispatch dispatch, ChannelSendContext context)
            throws IOException, GeneralSecurityException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channelCode", dispatch.channel().getChannelCode());
        payload.put("provider", dispatch.provider());
        payload.put("signature", dispatch.signature());
        payload.put("phone", dispatch.phone());
        payload.put("title", context.getTitle() == null ? "短信通知" : context.getTitle());
        payload.put("content", dispatch.content());
        if (context.getDeliveryId() != null) {
            payload.put("deliveryId", context.getDeliveryId());
        }
        if (context.getRecordId() != null) {
            payload.put("recordId", context.getRecordId());
        }
        if (context.getParams() != null && !context.getParams().isEmpty()) {
            Map<String, Object> filteredParams = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : context.getParams().entrySet()) {
                if (entry.getKey() != null && !entry.getKey().startsWith("_")) {
                    filteredParams.put(entry.getKey(), entry.getValue());
                }
            }
            if (!filteredParams.isEmpty()) {
                payload.put("params", filteredParams);
            }
        }
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String nonce = UUID.randomUUID().toString().replace("-", "");
        payload.put("timestamp", timestamp);
        payload.put("nonce", nonce);
        String body = json.writeValueAsString(payload);
        String signatureHex = HexFormat.of().formatHex(
                hmacSha256(dispatch.apiSecret().getBytes(StandardCharsets.UTF_8), timestamp + "\n" + body));
        return HttpRequest.newBuilder(dispatch.endpoint().uri())
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("X-Cloudflow-Key", dispatch.apiKey())
                .header("X-Cloudflow-Timestamp", timestamp)
                .header("X-Cloudflow-Nonce", nonce)
                .header("X-Cloudflow-Signature", signatureHex)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }

    private HttpRequest buildAliyunRequest(PreparedDispatch dispatch, ChannelSendContext context)
            throws IOException, GeneralSecurityException {
        Map<String, Object> params = context.getParams() == null ? Map.of() : context.getParams();
        String templateCode = stringParam(params, "smsTemplateCode");
        if (!StringUtils.hasText(templateCode)) {
            templateCode = dispatch.channel().getChannelCode();
        }
        Map<String, Object> templateVars = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().startsWith("_")
                    && !"smsTemplateCode".equals(entry.getKey()) && entry.getValue() != null) {
                templateVars.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        if (templateVars.isEmpty()) {
            templateVars.put("content", dispatch.content());
        }
        TreeMap<String, String> query = new TreeMap<>();
        query.put("AccessKeyId", dispatch.apiKey());
        query.put("Action", "SendSms");
        query.put("Format", "JSON");
        query.put("PhoneNumbers", dispatch.phone());
        query.put("SignName", dispatch.signature());
        query.put("SignatureMethod", "HMAC-SHA1");
        query.put("SignatureNonce", UUID.randomUUID().toString());
        query.put("SignatureVersion", "1.0");
        query.put("TemplateCode", templateCode);
        query.put("TemplateParam", json.writeValueAsString(templateVars));
        query.put("Timestamp", ISO_UTC.format(Instant.now()));
        query.put("Version", "2017-05-25");

        StringBuilder canonical = new StringBuilder();
        for (Map.Entry<String, String> entry : query.entrySet()) {
            if (!canonical.isEmpty()) {
                canonical.append('&');
            }
            canonical.append(percentEncode(entry.getKey())).append('=').append(percentEncode(entry.getValue()));
        }
        String stringToSign = "POST&%2F&" + percentEncode(canonical.toString());
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec((dispatch.apiSecret() + "&").getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        String signature = Base64.getEncoder().encodeToString(mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8)));
        String formBody = "Signature=" + percentEncode(signature) + "&" + canonical;
        return HttpRequest.newBuilder(dispatch.endpoint().uri())
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                .build();
    }

    private HttpRequest buildTencentRequest(PreparedDispatch dispatch, ChannelSendContext context)
            throws IOException, GeneralSecurityException {
        Map<String, Object> params = context.getParams() == null ? Map.of() : context.getParams();
        String sdkAppId = stringParam(params, "smsSdkAppId");
        if (!StringUtils.hasText(sdkAppId)) {
            sdkAppId = StringUtils.hasText(dispatch.channel().getCallbackUrl())
                    ? dispatch.channel().getCallbackUrl().trim()
                    : dispatch.channel().getChannelCode();
        }
        String templateId = stringParam(params, "smsTemplateCode");
        if (!StringUtils.hasText(templateId)) {
            templateId = dispatch.channel().getChannelCode();
        }
        ObjectNode bodyNode = json.createObjectNode();
        ArrayNode phones = bodyNode.putArray("PhoneNumberSet");
        phones.add(dispatch.phone().startsWith("+") ? dispatch.phone() : "+86" + dispatch.phone());
        bodyNode.put("SmsSdkAppId", sdkAppId);
        bodyNode.put("SignName", dispatch.signature());
        bodyNode.put("TemplateId", templateId);
        ArrayNode paramSet = bodyNode.putArray("TemplateParamSet");
        paramSet.add(dispatch.content());
        String body = json.writeValueAsString(bodyNode);

        Instant now = Instant.now();
        String timestamp = String.valueOf(now.getEpochSecond());
        String date = UTC_DATE.format(now);
        String service = "sms";
        String host = dispatch.endpoint().host();
        String hashedPayload = sha256Hex(body);
        String canonicalRequest = "POST\n/\n\ncontent-type:application/json; charset=utf-8\nhost:" + host
                + "\n\ncontent-type;host\n" + hashedPayload;
        String credentialScope = date + "/" + service + "/tc3_request";
        String stringToSign = "TC3-HMAC-SHA256\n" + timestamp + "\n" + credentialScope + "\n"
                + sha256Hex(canonicalRequest);
        byte[] secretDate = hmacSha256(("TC3" + dispatch.apiSecret()).getBytes(StandardCharsets.UTF_8), date);
        byte[] secretService = hmacSha256(secretDate, service);
        byte[] secretSigning = hmacSha256(secretService, "tc3_request");
        String signature = HexFormat.of().formatHex(hmacSha256(secretSigning, stringToSign));
        String authorization = "TC3-HMAC-SHA256 Credential=" + dispatch.apiKey() + "/" + credentialScope
                + ", SignedHeaders=content-type;host, Signature=" + signature;

        return HttpRequest.newBuilder(dispatch.endpoint().uri())
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Authorization", authorization)
                .header("X-TC-Action", "SendSms")
                .header("X-TC-Version", "2021-01-11")
                .header("X-TC-Timestamp", timestamp)
                .header("X-TC-Region", "ap-guangzhou")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }

    private ChannelSendResult parseProviderResponse(String provider, String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return ChannelSendResult.accepted("sms-" + UUID.randomUUID());
        }
        try {
            JsonNode root = json.readTree(responseBody);
            if (root == null || !root.isObject()) {
                return ChannelSendResult.unknown("SMS_OUTCOME_UNKNOWN");
            }
            if ("ALIYUN".equals(provider)) {
                String code = root.path("Code").asText("");
                if ("OK".equalsIgnoreCase(code)) {
                    String bizId = root.path("BizId").asText(root.path("RequestId").asText(""));
                    return ChannelSendResult.accepted(validMessageId(bizId));
                }
                if ("isv.BUSINESS_LIMIT_CONTROL".equals(code) || "Throttling".equalsIgnoreCase(code)) {
                    return ChannelSendResult.retryable("SMS_PROVIDER_THROTTLED");
                }
                return ChannelSendResult.failed("SMS_PROVIDER_REJECTED");
            }
            if ("TENCENT".equals(provider)) {
                JsonNode response = root.path("Response");
                if (response.has("Error")) {
                    return ChannelSendResult.failed("SMS_PROVIDER_REJECTED");
                }
                JsonNode statuses = response.path("SendStatusSet");
                if (statuses.isArray() && !statuses.isEmpty()) {
                    JsonNode first = statuses.get(0);
                    if ("Ok".equalsIgnoreCase(first.path("Code").asText(""))) {
                        String serialNo = first.path("SerialNo").asText(response.path("RequestId").asText(""));
                        return ChannelSendResult.accepted(validMessageId(serialNo));
                    }
                    return ChannelSendResult.failed("SMS_PROVIDER_REJECTED");
                }
                return ChannelSendResult.unknown("SMS_OUTCOME_UNKNOWN");
            }
            if (root.has("success") && !root.path("success").asBoolean(true)) {
                return ChannelSendResult.failed("SMS_PROVIDER_REJECTED");
            }
            if (root.has("code")) {
                String codeText = root.path("code").asText("");
                if (!codeText.isEmpty() && !List.of("0", "200", "OK", "SUCCESS").contains(codeText.toUpperCase(Locale.ROOT))) {
                    return ChannelSendResult.failed("SMS_PROVIDER_REJECTED");
                }
            }
            String messageId = firstText(root, "messageId", "bizId", "msgId", "requestId");
            return ChannelSendResult.accepted(validMessageId(messageId));
        } catch (IOException failure) {
            return ChannelSendResult.unknown("SMS_OUTCOME_UNKNOWN");
        }
    }

    private SysMessageChannel loadEnabledChannel(Long tenantId, Long channelId) {
        SysMessageChannel channel = channels.selectEnabledByIdAndType(tenantId, channelId, "SMS");
        if (channel == null) {
            throw new IllegalArgumentException("SMS_CHANNEL_DISABLED");
        }
        return channel;
    }

    private String resolvePhone(ChannelSendContext context) {
        if (context.getReceiver() == null) {
            throw new IllegalArgumentException("SMS_RECEIVER_MISSING");
        }
        String receiverType = context.getReceiver().getReceiverType() == null
                ? "USER"
                : context.getReceiver().getReceiverType().trim().toUpperCase(Locale.ROOT);
        if ("PHONE".equals(receiverType) || "SMS".equals(receiverType)) {
            return normalizePhone(context.getReceiver().getReceiverAddress());
        }
        if ("USER".equals(receiverType) && context.getReceiver().getReceiverId() != null) {
            SysUser user = users.selectActiveByTenantAndId(
                    context.getTenantId(), context.getReceiver().getReceiverId());
            if (user == null) {
                throw new IllegalArgumentException("SMS_RECEIVER_UNAVAILABLE");
            }
            return normalizePhone(user.getPhonenumber());
        }
        throw new IllegalArgumentException("SMS_RECEIVER_UNAVAILABLE");
    }

    private String decryptSecret(String secretCipher) {
        if (!StringUtils.hasText(secretCipher)) {
            throw new IllegalArgumentException("SMS_CREDENTIALS_REQUIRED");
        }
        String plain = cipher.decrypt(secretCipher);
        return requireText(plain, "SMS_CREDENTIALS_REQUIRED", 1024);
    }

    private static String normalizeProvider(String provider) {
        if (!StringUtils.hasText(provider)) {
            return "WEBHOOK";
        }
        String upper = provider.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("ALIYUN") || upper.contains("ALIBABA")) {
            return "ALIYUN";
        }
        if (upper.contains("TENCENT") || upper.contains("QCLOUD")) {
            return "TENCENT";
        }
        return upper;
    }

    private static String resolveEndpoint(String provider, String configuredEndpoint) {
        if (StringUtils.hasText(configuredEndpoint)) {
            return configuredEndpoint.trim();
        }
        if ("ALIYUN".equals(provider)) {
            return DEFAULT_ALIYUN_ENDPOINT;
        }
        if ("TENCENT".equals(provider)) {
            return DEFAULT_TENCENT_ENDPOINT;
        }
        throw new IllegalArgumentException("SMS_ENDPOINT_REQUIRED");
    }

    private static String normalizeContent(String rawContent) {
        if (!StringUtils.hasText(rawContent)) {
            throw new IllegalArgumentException("SMS_CONTENT_EMPTY");
        }
        String normalized = rawContent.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.isEmpty() || normalized.length() > 1000
                || normalized.codePoints().anyMatch(ch -> Character.isISOControl(ch) && ch != '\n' && ch != '\t')) {
            throw new IllegalArgumentException("SMS_CONTENT_INVALID");
        }
        return normalized;
    }

    private static String requireText(String value, String errorCode, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(errorCode);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength || trimmed.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(errorCode);
        }
        return trimmed;
    }

    private static String stringParam(Map<String, Object> params, String key) {
        Object value = params.get(key);
        return value == null ? null : String.valueOf(value).trim();
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode child = node.path(field);
            if (child.isTextual() && !child.asText().isBlank()) {
                return child.asText().trim();
            }
        }
        return "";
    }

    private static String validMessageId(String raw) {
        if (StringUtils.hasText(raw) && raw.length() <= 255
                && raw.codePoints().noneMatch(ch -> Character.isWhitespace(ch) || Character.isISOControl(ch))) {
            return raw;
        }
        return "sms-" + UUID.randomUUID();
    }

    private static String safeFailureCode(String candidate, String fallback) {
        return candidate != null && candidate.matches("[A-Z][A-Z0-9_]{0,63}") ? candidate : fallback;
    }

    private static byte[] hmacSha256(byte[] key, String message) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String value) throws GeneralSecurityException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static String percentEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A")
                .replace("%7E", "~");
    }

    private static HttpClient directHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .proxy(new ProxySelector() {
                    @Override
                    public List<Proxy> select(URI uri) {
                        return List.of(Proxy.NO_PROXY);
                    }

                    @Override
                    public void connectFailed(URI uri, SocketAddress address, IOException failure) {
                    }
                })
                .build();
    }

    private record PreparedDispatch(
            SysMessageChannel channel,
            String provider,
            SmsEndpointPolicy.VerifiedEndpoint endpoint,
            String apiKey,
            String apiSecret,
            String signature,
            String phone,
            String content) {
        @Override
        public String toString() {
            return "SmsChannelSender.PreparedDispatch[provider=" + provider + "]";
        }
    }

    private static final class BoundedBodySubscriber implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> delegate = HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private long received;
        private boolean finished;

        @Override
        public CompletionStage<byte[]> getBody() {
            return delegate.getBody();
        }

        @Override
        public void onSubscribe(Flow.Subscription incoming) {
            this.subscription = incoming;
            delegate.onSubscribe(incoming);
        }

        @Override
        public void onNext(List<ByteBuffer> buffers) {
            if (finished) {
                return;
            }
            for (ByteBuffer buffer : buffers) {
                received += buffer.remaining();
            }
            if (received > MAX_RESPONSE_BYTES) {
                finished = true;
                subscription.cancel();
                delegate.onError(new IOException("SMS_RESPONSE_TOO_LARGE"));
            } else {
                delegate.onNext(buffers);
            }
        }

        @Override
        public void onError(Throwable failure) {
            if (!finished) {
                finished = true;
                delegate.onError(failure);
            }
        }

        @Override
        public void onComplete() {
            if (!finished) {
                finished = true;
                delegate.onComplete();
            }
        }
    }
}
