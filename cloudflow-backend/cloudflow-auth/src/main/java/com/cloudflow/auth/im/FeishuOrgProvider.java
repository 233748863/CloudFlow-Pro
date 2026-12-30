package com.cloudflow.auth.im;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 飞书组织架构读取提供者（支持远端部门列表与组织同步快照生成）。
 */
@Component
public class FeishuOrgProvider implements ImOrgProvider {
    private final ImProperties properties;
    private final ImAccessTokens tokens;
    private final FeishuHttp http;

    @Autowired
    public FeishuOrgProvider(ImProperties properties, ImAccessTokens tokens) {
        this(properties, tokens, new FeishuHttp());
    }

    FeishuOrgProvider(ImProperties properties, ImAccessTokens tokens, FeishuHttp http) {
        this.properties = properties;
        this.tokens = tokens;
        this.http = http;
    }

    @Override
    public String providerType() {
        return ImProviderTypes.FEISHU;
    }

    @Override
    public List<ImOrgSnapshot.Department> departments(ImProviderCredentials credentials) {
        FeishuSdk sdk = sdk(credentials);
        FeishuSdk.DepartmentDirectory directory = sdk.departments();
        return directory.departments().values().stream()
                .sorted(Comparator.comparingLong(ImOrgSnapshot.Department::id))
                .toList();
    }

    @Override
    public ImOrgSnapshot snapshot(
            ImProviderCredentials credentials,
            ImConfigRequest.SyncScope scope,
            Set<String> managedUserIds) {
        ImOrgScope selectedScope = ImOrgScope.copy(scope);
        FeishuSdk sdk = sdk(credentials);
        FeishuSdk.DepartmentDirectory directory = sdk.departments();
        Map<Long, ImOrgSnapshot.Department> departments = directory.departments();
        Set<Long> selected = ImOrgTopology.select(departments, selectedScope.roots(), departments.keySet());
        Map<String, ImOrgSnapshot.Member> members = sdk.members(selected, directory.rawIds());
        return new ImOrgSnapshot(
                credentials.tenantId(),
                credentials.configId(),
                credentials.version(),
                credentials.corpId(),
                credentials.numericAgentId(),
                Instant.now(),
                selectedScope.localRootDeptId(),
                selectedScope.roots(),
                selectedScope.primaryDepartments(),
                departments.values().stream()
                        .filter(department -> selected.contains(department.id()))
                        .sorted(Comparator.comparingLong(ImOrgSnapshot.Department::id))
                        .toList(),
                members.values().stream()
                        .sorted(Comparator.comparing(ImOrgSnapshot.Member::id))
                        .toList(),
                List.of());
    }

    private FeishuSdk sdk(ImProviderCredentials credentials) {
        if (!properties.isEnabled()) {
            throw ImFailure.disabled();
        }
        return new FeishuSdk(
                credentials,
                http,
                () -> tokens.resolve(credentials, () -> FeishuSdk.fetchToken(credentials, http)),
                rejected -> tokens.discard(credentials, rejected));
    }
}
