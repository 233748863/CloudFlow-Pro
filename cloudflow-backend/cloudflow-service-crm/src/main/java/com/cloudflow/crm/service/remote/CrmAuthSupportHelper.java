package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.crm.exception.CrmBusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * CRM 调用 Auth 内部接口的强类型适配器，彻底替代跨库直查 sys_* 表。
 */
@Service
@RequiredArgsConstructor
public class CrmAuthSupportHelper {

    private final RemoteAuthCrmClient authClient;

    public List<String> listUserPermissions(Long userId) {
        if (userId == null || userId <= 0) {
            return List.of();
        }
        R<List<String>> res = authClient.listUserPermissions(userId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("权限服务暂时不可用，无法核验用户权限");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public boolean hasPermission(Long userId, String permCode) {
        if (userId == null || permCode == null || permCode.isBlank()) {
            return false;
        }
        return listUserPermissions(userId).contains(permCode);
    }

    public RemoteAuthCrmClient.UserInfo getUserInfo(Long userId) {
        if (userId == null || userId <= 0) {
            return null;
        }
        R<RemoteAuthCrmClient.UserInfo> res = authClient.getUserInfo(userId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("用户服务暂时不可用，无法查询用户信息");
        }
        return res.getData();
    }

    public List<Long> filterActiveUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        R<List<Long>> res = authClient.filterActiveUserIds(userIds);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("用户服务暂时不可用，无法核验有效用户");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<Long> listUserIdsByPermission(String permCode) {
        if (permCode == null || permCode.isBlank()) {
            return List.of();
        }
        R<List<Long>> res = authClient.listUserIdsByPermission(permCode);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("权限服务暂时不可用，无法查询权限持有人员");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteAuthCrmClient.RoleInfo> listUserRoles(Long userId) {
        if (userId == null || userId <= 0) {
            return List.of();
        }
        R<List<RemoteAuthCrmClient.RoleInfo>> res = authClient.listUserRoles(userId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("角色服务暂时不可用，无法查询用户角色");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public RemoteAuthCrmClient.DeptInfo getDept(Long deptId) {
        if (deptId == null || deptId <= 0) {
            return null;
        }
        R<RemoteAuthCrmClient.DeptInfo> res = authClient.getDept(deptId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("部门服务暂时不可用，无法查询部门信息");
        }
        return res.getData();
    }

    public List<RemoteAuthCrmClient.DeptInfo> listDeptTree() {
        R<List<RemoteAuthCrmClient.DeptInfo>> res = authClient.listDeptTree();
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("部门服务暂时不可用，无法查询部门树");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<Long> getDeptSubTreeIds(Long rootDeptId) {
        if (rootDeptId == null || rootDeptId <= 0) {
            return List.of();
        }
        List<RemoteAuthCrmClient.DeptInfo> tree = listDeptTree();
        List<Long> matched = new ArrayList<>();
        String token = "," + rootDeptId + ",";
        for (RemoteAuthCrmClient.DeptInfo dept : tree) {
            if (dept == null || dept.getDeptId() == null) {
                continue;
            }
            if (Objects.equals(dept.getDeptId(), rootDeptId)) {
                matched.add(dept.getDeptId());
                continue;
            }
            String ancestors = dept.getAncestors();
            if (ancestors != null && ("," + ancestors + ",").contains(token)) {
                matched.add(dept.getDeptId());
            }
        }
        return matched;
    }

    public Long findLeaderUserId(Long userId) {
        RemoteAuthCrmClient.UserInfo user = getUserInfo(userId);
        if (user == null || user.getDeptId() == null || user.getDeptId() <= 0) {
            return null;
        }
        List<RemoteAuthCrmClient.DeptInfo> tree = listDeptTree();
        Map<Long, RemoteAuthCrmClient.DeptInfo> byId = new LinkedHashMap<>();
        for (RemoteAuthCrmClient.DeptInfo dept : tree) {
            if (dept != null && dept.getDeptId() != null) {
                byId.put(dept.getDeptId(), dept);
            }
        }
        Long deptId = user.getDeptId();
        Set<Long> visited = new HashSet<>();
        while (deptId != null && deptId > 0 && visited.add(deptId)) {
            RemoteAuthCrmClient.DeptInfo dept = byId.get(deptId);
            if (dept == null) {
                return null;
            }
            if (dept.getLeaderUserId() != null && !Objects.equals(dept.getLeaderUserId(), userId)) {
                RemoteAuthCrmClient.UserInfo leader = getUserInfo(dept.getLeaderUserId());
                if (leader != null && "0".equals(leader.getStatus())) {
                    return leader.getUserId();
                }
            }
            deptId = dept.getParentId();
        }
        return null;
    }

    public String getConfig(String key) {
        R<String> res = authClient.getConfig(key);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("配置服务暂时不可用，无法读取配置: " + key);
        }
        return res.getData();
    }

    public List<RemoteAuthCrmClient.DictItem> listDictItems(String dictType) {
        R<List<RemoteAuthCrmClient.DictItem>> res = authClient.listDictItems(dictType);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("字典服务暂时不可用，无法读取字典: " + dictType);
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public RemoteAuthCrmClient.PortalIdentityInfo getPortalIdentity(Long portalUserId) {
        R<RemoteAuthCrmClient.PortalIdentityInfo> res = authClient.getPortalIdentity(portalUserId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("门户身份服务暂时不可用");
        }
        return res.getData();
    }

    public boolean isTenantActive(Long tenantId) {
        R<Boolean> res = authClient.isTenantActive(tenantId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("租户状态校验服务暂时不可用");
        }
        return Boolean.TRUE.equals(res.getData());
    }

    public List<RemoteAuthCrmClient.FileInfo> queryFiles(RemoteAuthCrmClient.FileQueryRequest request) {
        R<List<RemoteAuthCrmClient.FileInfo>> res = authClient.queryFiles(request);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("文件元数据服务暂时不可用");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public RemoteAuthCrmClient.FileInfo getFile(Long fileId) {
        R<RemoteAuthCrmClient.FileInfo> res = authClient.getFile(fileId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("文件元数据服务暂时不可用");
        }
        return res.getData();
    }

    public int bindFiles(RemoteAuthCrmClient.FileBindRequest request) {
        R<Integer> res = authClient.bindFiles(request);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            throw new CrmBusinessException("文件绑定服务暂时不可用");
        }
        return res.getData();
    }

    public Long registerPrivateFile(RemoteAuthCrmClient.PrivateFileCreateRequest request) {
        R<Long> res = authClient.registerPrivateFile(request);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            throw new CrmBusinessException("私有文件登记服务暂时不可用");
        }
        return res.getData();
    }
}
