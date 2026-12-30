package com.cloudflow.auth.im;

import com.cloudflow.common.message.channel.ChannelSendResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImMultiProviderTest {
    private HttpServer server;
    private int port;
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();

    @BeforeEach
    void startMockImServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", (HttpExchange exchange) -> {
            String path = exchange.getRequestURI().getPath();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastPath.set(path);
            lastBody.set(body);
            lastAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));

            String responseJson;
            if ("/gettoken".equals(path)) {
                responseJson = "{\"errcode\":0,\"errmsg\":\"ok\",\"access_token\":\"dt_token_abc123\",\"expires_in\":7200}";
            } else if ("/topapi/message/corpconversation/asyncsend_v2".equals(path)) {
                responseJson = "{\"errcode\":0,\"errmsg\":\"ok\",\"task_id\":987654321}";
            } else if ("/topapi/v2/department/listsub".equals(path)) {
                if (body.contains("\"dept_id\":1")) {
                    responseJson = "{\"errcode\":0,\"result\":[{\"dept_id\":10,\"parent_id\":1,\"name\":\"研发中心\"}]}";
                } else {
                    responseJson = "{\"errcode\":0,\"result\":[]}";
                }
            } else if ("/topapi/v2/user/list".equals(path)) {
                responseJson = "{\"errcode\":0,\"result\":{\"has_more\":false,\"list\":[{\"userid\":\"dt_u1\",\"name\":\"王五\",\"dept_id_list\":[10],\"active\":true,\"mobile\":\"13800138001\",\"email\":\"wangwu@example.com\"}]}}";
            } else if ("/topapi/v2/user/getuserinfo".equals(path)) {
                responseJson = "{\"errcode\":0,\"result\":{\"userid\":\"dt_u1\"}}";
            } else if ("/open-apis/auth/v3/tenant_access_token/internal".equals(path)) {
                responseJson = "{\"code\":0,\"msg\":\"ok\",\"tenant_access_token\":\"fs_token_xyz789\",\"expire\":7200}";
            } else if ("/open-apis/im/v1/messages".equals(path)) {
                responseJson = "{\"code\":0,\"msg\":\"success\",\"data\":{\"message_id\":\"om_feishu_msg_001\"}}";
            } else if ("/open-apis/contact/v3/departments/0/children".equals(path)) {
                responseJson = "{\"code\":0,\"data\":{\"has_more\":false,\"items\":[{\"department_id\":\"101\",\"parent_department_id\":\"0\",\"name\":\"产品部\",\"order\":10}]}}";
            } else if ("/open-apis/contact/v3/users/find_by_department".equals(path)) {
                responseJson = "{\"code\":0,\"data\":{\"has_more\":false,\"items\":[{\"user_id\":\"fs_u1\",\"name\":\"李四\",\"department_ids\":[\"101\"],\"mobile\":\"13900139001\",\"email\":\"lisi@example.com\",\"status\":{\"is_frozen\":false,\"is_resigned\":false}}]}}";
            } else if ("/open-apis/authen/v1/oidc/access_token".equals(path)) {
                responseJson = "{\"code\":0,\"data\":{\"access_token\":\"fs_user_token_1\"}}";
            } else if ("/open-apis/authen/v1/user_info".equals(path)) {
                responseJson = "{\"code\":0,\"data\":{\"user_id\":\"fs_u1\"}}";
            } else {
                responseJson = "{\"errcode\":0,\"code\":0}";
            }

            byte[] out = responseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        port = server.getAddress().getPort();
    }

    @AfterEach
    void stopMockImServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void configRulesAcceptWeComDingTalkAndFeishuAndRejectUnknownProviders() {
        ImProperties properties = new ImProperties();
        properties.setEnabled(true);
        properties.setSecretKey("test-im-master-secret-key-0123456789abcdef");
        properties.setPublicUrl("https://oa.cloudflow.example.com");
        ImSecretCipher cipher = new ImSecretCipher(properties);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ImConfigRules rules = new ImConfigRules(properties, cipher, validator, new ObjectMapper());

        assertTrue(rules.reason().contains("钉钉"));
        assertTrue(rules.reason().contains("飞书"));

        ImConfigRequest dtReq = newCreateRequest("DINGTALK", "dingCorp001", "280000101", "dingKey001", "dingSecret001");
        rules.request(dtReq, true);
        ImConfigRow dtRow = new ImConfigRow();
        dtRow.setTenantId(100000L);
        dtRow.setImType("DINGTALK");
        dtRow.setVersion(0);
        rules.assign(dtRow, dtReq);
        dtRow.setConfigId(2L);
        ImProviderCredentials dtCreds = rules.providerCredentials(dtRow);
        assertEquals("DINGTALK", dtCreds.imType());
        assertEquals("dingKey001", dtCreds.effectiveAppId());
        assertEquals(280000101L, dtCreds.numericAgentId());

        ImConfigRequest fsReq = newCreateRequest("FEISHU", "tenant_feishu_01", "cli_a1b2c3d4e5", "cli_a1b2c3d4e5", "fsSecret001");
        rules.request(fsReq, true);
        ImConfigRow fsRow = new ImConfigRow();
        fsRow.setTenantId(100000L);
        fsRow.setImType("FEISHU");
        fsRow.setVersion(0);
        rules.assign(fsRow, fsReq);
        fsRow.setConfigId(3L);
        ImProviderCredentials fsCreds = rules.providerCredentials(fsRow);
        assertEquals("FEISHU", fsCreds.imType());
        assertEquals("cli_a1b2c3d4e5", fsCreds.effectiveAppId());
        assertTrue(fsCreds.numericAgentId() > 0L);

        ImConfigRequest unknownReq = newCreateRequest("SLACK", "corp1", "1001", "k1", "s1");
        assertThrows(ImFailure.class, () -> rules.request(unknownReq, true));
    }

    @Test
    void dingTalkSdkTokenNoticeOrgSyncIdentityAndSsrfHostGuard() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        DingTalkHttp http = new DingTalkHttp(client, this::rewriteToLocal, Duration.ofSeconds(5));
        ImProviderCredentials creds = new ImProviderCredentials(
                "DINGTALK", 100000L, 2L, 0, "dingCorp001", "280000101", "dingKey001", "dingSecret001", null, null);

        ImAccessTokens.Grant grant = DingTalkSdk.fetchToken(creds, http);
        assertEquals("dt_token_abc123", grant.token());
        assertEquals(7200, grant.expiresIn());

        DingTalkSdk sdk = new DingTalkSdk(creds, http, grant::token, rejected -> {});
        ChannelSendResult sent = sdk.sendWorkNotice(new ImMessageSender.Notice(
                "dt_u1", "审批待办", "您有一条报销单待审批", "https://oa.cloudflow.example.com/workflow/task/1"));
        assertTrue(sent.isSuccess());
        assertEquals("dt-987654321", sent.getProviderMessageId());
        assertTrue(lastBody.get().contains("\"action_card\""));

        Map<Long, ImOrgSnapshot.Department> depts = sdk.departments();
        assertTrue(depts.containsKey(10L));
        Map<String, ImOrgSnapshot.Member> members = sdk.members(Set.of(10L));
        assertTrue(members.containsKey("dt_u1"));
        assertEquals("dt_u1", sdk.identifyUser("auth_code_123"));

        assertThrows(ImFailure.class, () -> DingTalkHttp.validate("GET", URI.create("https://evil.example.com/gettoken")));
        assertThrows(ImFailure.class, () -> DingTalkHttp.validate("GET", URI.create("http://oapi.dingtalk.com/gettoken")));
    }

    @Test
    void feishuSdkTokenMessageOrgSyncIdentityAndProbeDispatch() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        FeishuHttp feishuHttp = new FeishuHttp(client, this::rewriteToLocal, Duration.ofSeconds(5));
        DingTalkHttp dingTalkHttp = new DingTalkHttp(client, this::rewriteToLocal, Duration.ofSeconds(5));
        ImProviderCredentials creds = new ImProviderCredentials(
                "FEISHU", 100000L, 3L, 0, "tenant_feishu_01", "cli_a1b2c3d4e5", "cli_a1b2c3d4e5", "fsSecret001", null, null);

        ImConnectionProbe probe = new ImConnectionProbe(new WeComHttp(), dingTalkHttp, feishuHttp);
        probe.test(creds);
        assertEquals("/open-apis/auth/v3/tenant_access_token/internal", lastPath.get());

        ImAccessTokens.Grant grant = FeishuSdk.fetchToken(creds, feishuHttp);
        assertEquals("fs_token_xyz789", grant.token());

        FeishuSdk sdk = new FeishuSdk(creds, feishuHttp, grant::token, rejected -> {});
        ChannelSendResult sent = sdk.sendMessage(
                new ImMessageSender.Notice("fs_u1", "采购审批", "采购申请已提交", "https://oa.cloudflow.example.com/oa/purchase/1"),
                "uuid-test-1");
        assertTrue(sent.isSuccess());
        assertEquals("om_feishu_msg_001", sent.getProviderMessageId());
        assertEquals("Bearer fs_token_xyz789", lastAuth.get());
        assertTrue(lastBody.get().contains("\"msg_type\":\"post\""));

        FeishuSdk.DepartmentDirectory directory = sdk.departments();
        assertEquals(1, directory.departments().size());
        Map<String, ImOrgSnapshot.Member> members = sdk.members(directory.departments().keySet(), directory.rawIds());
        assertTrue(members.containsKey("fs_u1"));
        assertEquals("fs_u1", sdk.identifyUser("fs_auth_code_123"));

        assertThrows(ImFailure.class, () -> FeishuHttp.validate("POST", URI.create("https://evil.example.com/open-apis/im/v1/messages")));
        assertFalse(creds.toString().contains("fsSecret001"));
    }

    private URI rewriteToLocal(URI official) {
        String query = official.getRawQuery() == null ? "" : "?" + official.getRawQuery();
        return URI.create("http://127.0.0.1:" + port + official.getRawPath() + query);
    }

    private static ImConfigRequest newCreateRequest(
            String imType, String corpId, String agentId, String appKey, String appSecret) {
        ImConfigRequest req = new ImConfigRequest();
        req.setImType(imType);
        req.setCorpId(corpId);
        req.setAgentId(agentId);
        req.setAppKey(secretChange(ImConfigRequest.SecretAction.REPLACE, appKey));
        req.setAppSecret(secretChange(ImConfigRequest.SecretAction.REPLACE, appSecret));
        req.setToken(secretChange(ImConfigRequest.SecretAction.CLEAR, null));
        req.setAesKey(secretChange(ImConfigRequest.SecretAction.CLEAR, null));
        req.setSyncEnabled(false);
        req.setLoginEnabled(false);
        req.setMessageEnabled(true);
        req.setTodoEnabled(false);
        req.setStatus("DISABLED");
        return req;
    }

    private static ImConfigRequest.SecretChange secretChange(ImConfigRequest.SecretAction action, String value) {
        ImConfigRequest.SecretChange change = new ImConfigRequest.SecretChange();
        change.setAction(action);
        change.setValue(value);
        return change;
    }
}
