package com.cloudflow.auth.im;

import com.cloudflow.common.message.channel.ChannelSendResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 钉钉开放平台核心协议适配器（凭据获取、工作通知发送、通讯录部门与成员读取、免登身份识别）。
 */
final class DingTalkSdk {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final ImProviderCredentials credentials;
    private final DingTalkHttp http;
    private final Supplier<String> tokens;
    private final Consumer<String> invalidTokens;

    DingTalkSdk(
            ImProviderCredentials credentials,
            DingTalkHttp http,
            Supplier<String> tokens,
            Consumer<String> invalidTokens) {
        this.credentials = credentials;
        this.http = http;
        this.tokens = tokens;
        this.invalidTokens = invalidTokens;
    }

    static ImAccessTokens.Grant fetchToken(ImProviderCredentials credentials, DingTalkHttp http) {
        String url = "https://oapi.dingtalk.com/gettoken?appkey=" + encode(credentials.effectiveAppId())
                + "&appsecret=" + encode(credentials.appSecret());
        try {
            JsonNode result = JSON.readTree(http.exchange("GET", URI.create(url), null));
            if (!result.path("access_token").isTextual() || !result.path("expires_in").isIntegralNumber()
                    || !result.path("expires_in").canConvertToInt()) {
                throw ImFailure.remote();
            }
            return new ImAccessTokens.Grant(result.path("access_token").textValue(), result.path("expires_in").intValue());
        } catch (IOException failure) {
            throw ImFailure.remote();
        }
    }

    ChannelSendResult sendWorkNotice(ImMessageSender.Notice notice) {
        if (notice == null || !ImMessageContent.member(notice.externalUserId())) {
            return ChannelSendResult.failed("IM_MESSAGE_CONTENT_INVALID");
        }
        String body;
        try {
            body = buildNoticePayload(notice);
        } catch (RuntimeException | IOException failure) {
            return ChannelSendResult.failed("IM_MESSAGE_CONTENT_INVALID");
        }
        String response;
        try {
            response = postAuthorized("https://oapi.dingtalk.com/topapi/message/corpconversation/asyncsend_v2", body);
        } catch (ImFailure failure) {
            if ("IM_PROVIDER_UNCERTAIN".equals(failure.getReasonCode())) {
                return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
            }
            if ("IM_TOKEN_REJECTED".equals(failure.getReasonCode())) {
                return ChannelSendResult.retryable("IM_MESSAGE_TOKEN_REJECTED");
            }
            if ("IM_PROVIDER_REJECTED".equals(failure.getReasonCode())) {
                Integer code = failure.getProviderErrorCode();
                return code == null || code == -1 || code == 90018
                        ? ChannelSendResult.retryable("IM_MESSAGE_PROVIDER_UNAVAILABLE")
                        : ChannelSendResult.failed("IM_MESSAGE_PROVIDER_REJECTED");
            }
            return ChannelSendResult.failed("IM_MESSAGE_CONFIGURATION_INVALID");
        } catch (RuntimeException failure) {
            return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
        }
        try {
            JsonNode result = JSON.readTree(response);
            JsonNode taskIdNode = result.path("task_id");
            if (taskIdNode.isMissingNode() || taskIdNode.isNull()) {
                return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
            }
            String taskId = taskIdNode.asText("").trim();
            if (taskId.isEmpty() || taskId.length() > 200) {
                return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
            }
            return ChannelSendResult.accepted("dt-" + taskId);
        } catch (IOException | RuntimeException failure) {
            return ChannelSendResult.unknown("IM_MESSAGE_OUTCOME_UNKNOWN");
        }
    }

    Map<Long, ImOrgSnapshot.Department> departments() {
        Map<Long, ImOrgSnapshot.Department> collected = new LinkedHashMap<>();
        collected.put(1L, new ImOrgSnapshot.Department(1L, 0L, "企业根部门", 0L));
        ArrayDeque<Long> queue = new ArrayDeque<>();
        queue.addLast(1L);
        while (!queue.isEmpty()) {
            long parentId = queue.removeFirst();
            ObjectNode req = JSON.createObjectNode();
            req.put("dept_id", parentId);
            String raw = postAuthorized("https://oapi.dingtalk.com/topapi/v2/department/listsub", req.toString());
            try {
                JsonNode items = JSON.readTree(raw).path("result");
                if (!items.isArray()) {
                    continue;
                }
                for (JsonNode item : items) {
                    long deptId = item.path("dept_id").asLong(-1L);
                    long parent = item.path("parent_id").asLong(parentId);
                    String name = item.path("name").asText("").trim();
                    if (deptId <= 0 || name.isEmpty()) {
                        continue;
                    }
                    if (collected.size() >= WeComOrgReader.MAX_DEPARTMENTS) {
                        throw ImFailure.orgIncomplete();
                    }
                    if (collected.putIfAbsent(deptId, new ImOrgSnapshot.Department(deptId, parent, name, 0L)) == null) {
                        queue.addLast(deptId);
                    }
                }
            } catch (IOException failure) {
                throw ImFailure.orgIncomplete();
            }
        }
        return collected;
    }

    Map<String, ImOrgSnapshot.Member> members(Set<Long> departmentIds) {
        Map<String, ImOrgSnapshot.Member> collected = new LinkedHashMap<>();
        for (Long deptId : departmentIds) {
            long cursor = 0L;
            boolean hasMore = true;
            int guard = 0;
            while (hasMore && guard++ < 200) {
                ObjectNode req = JSON.createObjectNode();
                req.put("dept_id", deptId);
                req.put("cursor", cursor);
                req.put("size", 100);
                String raw = postAuthorized("https://oapi.dingtalk.com/topapi/v2/user/list", req.toString());
                try {
                    JsonNode result = JSON.readTree(raw).path("result");
                    JsonNode list = result.path("list");
                    if (list.isArray()) {
                        for (JsonNode item : list) {
                            String userId = item.path("userid").asText("").trim();
                            String name = item.path("name").asText("").trim();
                            if (userId.isEmpty() || name.isEmpty()) {
                                continue;
                            }
                            List<Long> depts = new ArrayList<>();
                            JsonNode deptArray = item.path("dept_id_list");
                            if (deptArray.isArray()) {
                                for (JsonNode d : deptArray) {
                                    long parsed = d.asLong(-1L);
                                    if (parsed > 0 && !depts.contains(parsed)) {
                                        depts.add(parsed);
                                    }
                                }
                            }
                            if (depts.isEmpty()) {
                                depts.add(deptId);
                            }
                            int status = item.path("active").asBoolean(true) ? 1 : 4;
                            ImOrgSnapshot.Field mobile = optionalField(item, "mobile");
                            ImOrgSnapshot.Field email = optionalField(item, "email");
                            ImOrgSnapshot.Field avatar = optionalField(item, "avatar");
                            if (collected.size() >= WeComOrgReader.MAX_MEMBERS) {
                                throw ImFailure.orgIncomplete();
                            }
                            collected.putIfAbsent(userId, new ImOrgSnapshot.Member(
                                    userId, name, depts, status, mobile, email, avatar));
                        }
                    }
                    hasMore = result.path("has_more").asBoolean(false);
                    cursor = result.path("next_cursor").asLong(0L);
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
        req.put("code", authCode);
        String raw = postAuthorized("https://oapi.dingtalk.com/topapi/v2/user/getuserinfo", req.toString());
        try {
            String userId = JSON.readTree(raw).path("result").path("userid").asText("").trim();
            if (userId.isEmpty() || userId.length() > 128 || userId.chars().anyMatch(Character::isISOControl)) {
                throw ImFailure.remote();
            }
            return userId;
        } catch (IOException failure) {
            throw ImFailure.remote();
        }
    }

    private String buildNoticePayload(ImMessageSender.Notice notice) throws IOException {
        String title = notice.title() == null ? "" : notice.title().trim();
        String content = notice.content() == null ? "" : notice.content().trim();
        if (content.isEmpty()) {
            throw ImFailure.configuration();
        }
        ObjectNode payload = JSON.createObjectNode();
        payload.put("agent_id", credentials.numericAgentId());
        payload.put("userid_list", notice.externalUserId());
        ObjectNode msg = payload.putObject("msg");
        if (notice.linkUrl() == null) {
            String combined = title.isEmpty() ? content : title + "\n" + content;
            if (combined.getBytes(StandardCharsets.UTF_8).length > 2048) {
                throw ImFailure.configuration();
            }
            msg.put("msgtype", "text");
            msg.putObject("text").put("content", combined);
        } else {
            URI link = URI.create(notice.linkUrl());
            if (!"https".equals(link.getScheme()) || link.getHost() == null || link.getRawUserInfo() != null) {
                throw ImFailure.configuration();
            }
            msg.put("msgtype", "action_card");
            ObjectNode card = msg.putObject("action_card");
            card.put("title", title.isEmpty() ? "消息通知" : title);
            card.put("markdown", content);
            card.put("single_title", "查看详情");
            card.put("single_url", notice.linkUrl());
        }
        return JSON.writeValueAsString(payload);
    }

    private String postAuthorized(String url, String content) {
        String accessToken = tokens.get();
        URI authorized = URI.create(url + "?access_token=" + encode(accessToken));
        try {
            return http.exchange("POST", authorized, content);
        } catch (ImFailure failure) {
            if ("IM_TOKEN_REJECTED".equals(failure.getReasonCode())) {
                invalidTokens.accept(accessToken);
            }
            throw failure;
        }
    }

    private static ImOrgSnapshot.Field optionalField(JsonNode node, String field) {
        if (!node.has(field) || node.path(field).isNull()) {
            return new ImOrgSnapshot.Field(false, null);
        }
        String value = node.path(field).asText("").trim();
        return value.isEmpty() ? new ImOrgSnapshot.Field(false, null) : new ImOrgSnapshot.Field(true, value);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    @Override
    public String toString() {
        return "DingTalkSdk[configId=" + credentials.configId() + "]";
    }
}
