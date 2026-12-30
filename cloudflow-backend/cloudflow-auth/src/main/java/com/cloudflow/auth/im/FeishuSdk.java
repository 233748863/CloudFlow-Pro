package com.cloudflow.auth.im;

import com.cloudflow.common.message.channel.ChannelSendResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 飞书开放平台核心协议适配器（tenant_access_token 获取、IM 消息推送、通讯录部门与成员同步、OIDC 用户识别）。
 */
final class FeishuSdk {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final ImProviderCredentials credentials;
    private final FeishuHttp http;
    private final Supplier<String> tokens;
    private final Consumer<String> invalidTokens;

    FeishuSdk(
            ImProviderCredentials credentials,
            FeishuHttp http,
            Supplier<String> tokens,
            Consumer<String> invalidTokens) {
        this.credentials = credentials;
        this.http = http;
        this.tokens = tokens;
        this.invalidTokens = invalidTokens;
    }

    static ImAccessTokens.Grant fetchToken(ImProviderCredentials credentials, FeishuHttp http) {
        ObjectNode req = JSON.createObjectNode();
        req.put("app_id", credentials.effectiveAppId());
        req.put("app_secret", credentials.appSecret());
        try {
            String raw = http.exchange("POST",
                    URI.create("https://open.feishu.cn/open-apis/auth/v3/tenant_access_token/internal"),
                    null, req.toString());
            JsonNode result = JSON.readTree(raw);
            if (!result.path("tenant_access_token").isTextual() || !result.path("expire").isIntegralNumber()
                    || !result.path("expire").canConvertToInt()) {
                throw ImFailure.remote();
            }
            return new ImAccessTokens.Grant(result.path("tenant_access_token").textValue(), result.path("expire").intValue());
        } catch (IOException failure) {
            throw ImFailure.remote();
        }
    }

    ChannelSendResult sendMessage(ImMessageSender.Notice notice, String idempotencyUuid) {
        if (notice == null || !ImMessageContent.member(notice.externalUserId())) {
            return ChannelSendResult.failed("IM_MESSAGE_CONTENT_INVALID");
        }
        String body;
        try {
            body = buildMessagePayload(notice, idempotencyUuid);
        } catch (RuntimeException | IOException failure) {
            return ChannelSendResult.failed("IM_MESSAGE_CONTENT_INVALID");
        }
        String response;
        try {
            response = authorized("POST",
                    "https://open.feishu.cn/open-apis/im/v1/messages?receive_id_type=user_id",
                    body);
        } catch (ImFailure failure) {
            if ("IM_PROVIDER_UNCERTAIN".equals(failure.getReasonCode())) {
                return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
            }
            if ("IM_TOKEN_REJECTED".equals(failure.getReasonCode())) {
                return ChannelSendResult.retryable("IM_MESSAGE_TOKEN_REJECTED");
            }
            if ("IM_PROVIDER_REJECTED".equals(failure.getReasonCode())) {
                Integer code = failure.getProviderErrorCode();
                return code == null || code == 99991400 || code == 99991401
                        ? ChannelSendResult.retryable("IM_MESSAGE_PROVIDER_UNAVAILABLE")
                        : ChannelSendResult.failed("IM_MESSAGE_PROVIDER_REJECTED");
            }
            return ChannelSendResult.failed("IM_MESSAGE_CONFIGURATION_INVALID");
        } catch (RuntimeException failure) {
            return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
        }
        try {
            JsonNode result = JSON.readTree(response);
            String messageId = result.path("data").path("message_id").asText("").trim();
            if (messageId.isEmpty() || messageId.length() > 255
                    || messageId.codePoints().anyMatch(ch -> Character.isWhitespace(ch) || Character.isISOControl(ch))) {
                return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
            }
            return ChannelSendResult.accepted(messageId);
        } catch (IOException | RuntimeException failure) {
            return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
        }
    }

    DepartmentDirectory departments() {
        Map<Long, ImOrgSnapshot.Department> collected = new LinkedHashMap<>();
        Map<Long, String> rawIds = new LinkedHashMap<>();
        String pageToken = null;
        boolean hasMore = true;
        int guard = 0;
        while (hasMore && guard++ < 100) {
            String url = "https://open.feishu.cn/open-apis/contact/v3/departments/0/children?fetch_child=true&page_size=50&department_id_type=department_id"
                    + (pageToken == null ? "" : "&page_token=" + encode(pageToken));
            String raw = authorized("GET", url, null);
            try {
                JsonNode data = JSON.readTree(raw).path("data");
                JsonNode items = data.path("items");
                if (items.isArray()) {
                    for (JsonNode item : items) {
                        String rawDeptId = item.path("department_id").asText("").trim();
                        String rawParentId = item.path("parent_department_id").asText("0").trim();
                        String name = item.path("name").asText("").trim();
                        if (rawDeptId.isEmpty() || name.isEmpty()) {
                            continue;
                        }
                        long deptId = toDepartmentId(rawDeptId);
                        long parentId = "0".equals(rawParentId) || rawParentId.isEmpty() ? 0L : toDepartmentId(rawParentId);
                        if (deptId == parentId) {
                            parentId = 0L;
                        }
                        long order = Math.max(0L, item.path("order").asLong(0L));
                        if (collected.size() >= WeComOrgReader.MAX_DEPARTMENTS) {
                            throw ImFailure.orgIncomplete();
                        }
                        collected.putIfAbsent(deptId, new ImOrgSnapshot.Department(deptId, parentId, name, order));
                        rawIds.putIfAbsent(deptId, rawDeptId);
                    }
                }
                hasMore = data.path("has_more").asBoolean(false);
                String next = data.path("page_token").asText("").trim();
                pageToken = hasMore && !next.isEmpty() ? next : null;
                if (pageToken == null) {
                    hasMore = false;
                }
            } catch (IOException failure) {
                throw ImFailure.orgIncomplete();
            }
        }
        return new DepartmentDirectory(collected, rawIds);
    }

    Map<String, ImOrgSnapshot.Member> members(Set<Long> selectedDepartments, Map<Long, String> rawDeptIds) {
        Map<String, ImOrgSnapshot.Member> collected = new LinkedHashMap<>();
        for (Long deptId : selectedDepartments) {
            String rawDeptId = rawDeptIds.getOrDefault(deptId, String.valueOf(deptId));
            String pageToken = null;
            boolean hasMore = true;
            int guard = 0;
            while (hasMore && guard++ < 200) {
                String url = "https://open.feishu.cn/open-apis/contact/v3/users/find_by_department?department_id="
                        + encode(rawDeptId) + "&department_id_type=department_id&user_id_type=user_id&page_size=50"
                        + (pageToken == null ? "" : "&page_token=" + encode(pageToken));
                String raw = authorized("GET", url, null);
                try {
                    JsonNode data = JSON.readTree(raw).path("data");
                    JsonNode items = data.path("items");
                    if (items.isArray()) {
                        for (JsonNode item : items) {
                            String userId = item.path("user_id").asText("").trim();
                            if (userId.isEmpty()) {
                                userId = item.path("open_id").asText("").trim();
                            }
                            String name = item.path("name").asText("").trim();
                            if (userId.isEmpty() || name.isEmpty()) {
                                continue;
                            }
                            List<Long> deptList = new ArrayList<>();
                            JsonNode deptNodes = item.path("department_ids");
                            if (deptNodes.isArray()) {
                                for (JsonNode d : deptNodes) {
                                    String rawD = d.asText("").trim();
                                    if (!rawD.isEmpty() && !"0".equals(rawD)) {
                                        long mapped = toDepartmentId(rawD);
                                        if (!deptList.contains(mapped)) {
                                            deptList.add(mapped);
                                        }
                                    }
                                }
                            }
                            if (deptList.isEmpty()) {
                                deptList.add(deptId);
                            }
                            JsonNode statusNode = item.path("status");
                            int status = statusNode.path("is_frozen").asBoolean(false)
                                    || statusNode.path("is_resigned").asBoolean(false) ? 2 : 1;
                            ImOrgSnapshot.Field mobile = optionalField(item, "mobile");
                            ImOrgSnapshot.Field email = optionalField(item, "email");
                            ImOrgSnapshot.Field avatar = optionalAvatar(item);
                            if (collected.size() >= WeComOrgReader.MAX_MEMBERS) {
                                throw ImFailure.orgIncomplete();
                            }
                            collected.putIfAbsent(userId, new ImOrgSnapshot.Member(
                                    userId, name, deptList, status, mobile, email, avatar));
                        }
                    }
                    hasMore = data.path("has_more").asBoolean(false);
                    String next = data.path("page_token").asText("").trim();
                    pageToken = hasMore && !next.isEmpty() ? next : null;
                    if (pageToken == null) {
                        hasMore = false;
                    }
                } catch (IOException failure) {
                    throw ImFailure.orgIncomplete();
                }
            }
        }
        return collected;
    }

    String identifyUser(String authCode) {
        if (authCode == null || !authCode.matches("[A-Za-z0-9_-]{1,512}")) {
            throw ImFailure.configuration();
        }
        ObjectNode req = JSON.createObjectNode();
        req.put("grant_type", "authorization_code");
        req.put("code", authCode);
        String tokenRaw = authorized("POST", "https://open.feishu.cn/open-apis/authen/v1/oidc/access_token", req.toString());
        try {
            String userAccessToken = JSON.readTree(tokenRaw).path("data").path("access_token").asText("").trim();
            if (userAccessToken.isEmpty()) {
                throw ImFailure.remote();
            }
            String userRaw = http.exchange("GET",
                    URI.create("https://open.feishu.cn/open-apis/authen/v1/user_info"),
                    userAccessToken, null);
            JsonNode data = JSON.readTree(userRaw).path("data");
            String userId = data.path("user_id").asText("").trim();
            if (userId.isEmpty()) {
                userId = data.path("open_id").asText("").trim();
            }
            if (userId.isEmpty() || userId.length() > 128 || userId.chars().anyMatch(Character::isISOControl)) {
                throw ImFailure.remote();
            }
            return userId;
        } catch (IOException failure) {
            throw ImFailure.remote();
        }
    }

    private String buildMessagePayload(ImMessageSender.Notice notice, String idempotencyUuid) throws IOException {
        String title = notice.title() == null ? "" : notice.title().trim();
        String content = notice.content() == null ? "" : notice.content().trim();
        if (content.isEmpty()) {
            throw ImFailure.configuration();
        }
        ObjectNode request = JSON.createObjectNode();
        request.put("receive_id", notice.externalUserId());
        if (notice.linkUrl() == null) {
            String combined = title.isEmpty() ? content : title + "\n" + content;
            if (combined.getBytes(StandardCharsets.UTF_8).length > 4096) {
                throw ImFailure.configuration();
            }
            request.put("msg_type", "text");
            ObjectNode textObj = JSON.createObjectNode();
            textObj.put("text", combined);
            request.put("content", JSON.writeValueAsString(textObj));
        } else {
            URI link = URI.create(notice.linkUrl());
            if (!"https".equals(link.getScheme()) || link.getHost() == null || link.getRawUserInfo() != null) {
                throw ImFailure.configuration();
            }
            request.put("msg_type", "post");
            ObjectNode postObj = JSON.createObjectNode();
            ObjectNode zhCn = postObj.putObject("zh_cn");
            zhCn.put("title", title.isEmpty() ? "消息通知" : title);
            ArrayNode rows = zhCn.putArray("content");
            ArrayNode row1 = rows.addArray();
            row1.addObject().put("tag", "text").put("text", content);
            ArrayNode row2 = rows.addArray();
            row2.addObject().put("tag", "a").put("text", "点击查看详情").put("href", notice.linkUrl());
            request.put("content", JSON.writeValueAsString(postObj));
        }
        request.put("uuid", idempotencyUuid == null || idempotencyUuid.isBlank()
                ? UUID.randomUUID().toString()
                : idempotencyUuid);
        return JSON.writeValueAsString(request);
    }

    private String authorized(String method, String url, String content) {
        String accessToken = tokens.get();
        try {
            return http.exchange(method, URI.create(url), accessToken, content);
        } catch (ImFailure failure) {
            if ("IM_TOKEN_REJECTED".equals(failure.getReasonCode())) {
                invalidTokens.accept(accessToken);
            }
            throw failure;
        }
    }

    static long toDepartmentId(String rawDeptId) {
        if (rawDeptId.matches("[1-9][0-9]{0,18}")) {
            try {
                return Long.parseLong(rawDeptId);
            } catch (NumberFormatException ignored) {
            }
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawDeptId.getBytes(StandardCharsets.UTF_8));
            long hash = ByteBuffer.wrap(digest).getLong() & 0x1FFFFFFFFFFFFFL;
            return hash == 0L ? 1L : hash;
        } catch (NoSuchAlgorithmException failure) {
            throw ImFailure.orgIncomplete();
        }
    }

    private static ImOrgSnapshot.Field optionalField(JsonNode node, String field) {
        if (!node.has(field) || node.path(field).isNull()) {
            return new ImOrgSnapshot.Field(false, null);
        }
        String value = node.path(field).asText("").trim();
        return value.isEmpty() ? new ImOrgSnapshot.Field(false, null) : new ImOrgSnapshot.Field(true, value);
    }

    private static ImOrgSnapshot.Field optionalAvatar(JsonNode node) {
        JsonNode avatar = node.path("avatar");
        if (avatar.isObject()) {
            String url = avatar.path("avatar_240").asText(avatar.path("avatar_origin").asText("")).trim();
            return url.isEmpty() ? new ImOrgSnapshot.Field(false, null) : new ImOrgSnapshot.Field(true, url);
        }
        return new ImOrgSnapshot.Field(false, null);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    record DepartmentDirectory(Map<Long, ImOrgSnapshot.Department> departments, Map<Long, String> rawIds) {
    }

    @Override
    public String toString() {
        return "FeishuSdk[configId=" + credentials.configId() + "]";
    }
}
