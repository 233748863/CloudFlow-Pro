package com.cloudflow.auth.im;

import java.util.List;
import java.util.Set;

public interface ImOrgProvider {
    String providerType();

    default List<ImOrgSnapshot.Department> departments(WeComCredentials credentials) {
        throw ImFailure.unsupported();
    }

    default List<ImOrgSnapshot.Department> departments(ImProviderCredentials credentials) {
        return departments(credentials.toWeComCredentials());
    }

    default ImOrgSnapshot snapshot(WeComCredentials credentials, ImConfigRequest.SyncScope scope) {
        return snapshot(credentials, scope, Set.of());
    }

    default ImOrgSnapshot snapshot(WeComCredentials credentials, ImConfigRequest.SyncScope scope, Set<String> managedUserIds) {
        throw ImFailure.unsupported();
    }

    default ImOrgSnapshot snapshot(ImProviderCredentials credentials, ImConfigRequest.SyncScope scope, Set<String> managedUserIds) {
        return snapshot(credentials.toWeComCredentials(), scope, managedUserIds);
    }
}
