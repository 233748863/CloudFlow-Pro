package com.cloudflow.workflow.domain.dto.directory;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
public class AuthDirectoryResolveReq implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private List<Long> userIds;
    private List<String> userNames;
    private List<Long> deptIds;
    private List<String> deptNames;
    private List<Long> roleIds;
    private List<String> roleKeys;
    private List<String> roleNames;
    private Boolean includeInactive;
    private Boolean includeAllTenantUsers;
    private Boolean includeAllTenantDepts;
    private Boolean includeAllTenantRoles;
    private Long checkAdminUserId;
}
