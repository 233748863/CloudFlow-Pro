package com.cloudflow.auth.im;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 钉钉组织架构读取提供者（支持远端部门列表与组织同步快照生成）。
 */
@Component
public class DingTalkOrgProvider implements ImOrgProvider {
    private final ImProperties properties;
    private final ImAccessTokens tokens;
    private final DingTalkHttp http;

    @Autowired
    public DingTalkOrgProvider(ImProperties properties, ImAccessTokens tokens) {
        this(properties, tokens, new DingTalkHttp());
    }

    DingTalkOrgProvider(ImProperties properties, ImAccessTokens tokens, DingTalkHttp http) {
        this.properties = properties;
        this.tokens = tokens;
        this.http = http;
    }

    @Override
    public String providerType() {
        return ImProviderTypes.DINGTALK;
    }

    @Override
    public List<ImOrgSnapshot.Department> departments(ImProviderCredentials credentials) {
        DingTalkSdk sdk = sdk(credentials);
        Map<Long, ImOrgSnapshot.Department> departments = sdk.departments();
        return departments.values().stream()
                .sorted(Comparator.comparingLong(ImOrgSnapshot.Department::id))
                .toList();
    }

    @Override
    public ImOrgSnapshot snapshot(
            ImProviderCredentials credentials,
            ImConfigRequest.SyncScope scope,
            Set<String> managedUserIds) {
        ImOrgScope selectedScope = ImOrgScope.copy(scope);
        DingTalkSdk sdk = sdk(credentials);
        Map<Long, ImOrgSnapshot.Department> departments = sdk.departments();
        Set<Long> selected = ImOrgTopology.select(departments, selectedScope.roots(), departments.keySet());
        Map<String, ImOrgSnapshot.Member> members = sdk.members(selected);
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

    private DingTalkSdk sdk(ImProviderCredentials credentials) {
        if (!properties.isEnabled()) {
            throw ImFailure.disabled();
        }
        return new DingTalkSdk(
                credentials,
                http,
                () -> tokens.resolve(credentials, () -> DingTalkSdk.fetchToken(credentials, http)),
                rejected -> tokens.discard(credentials, rejected));
    }
}
