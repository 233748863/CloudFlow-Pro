package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import lombok.Data;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.List;

@FeignClient(
        name = "cloudflow-auth",
        contextId = "crmRemoteAuthCrmClient",
        path = "/inner/auth/crm"
)
public interface RemoteAuthCrmClient {

    @GetMapping("/users/{userId}/permissions")
    R<List<String>> listUserPermissions(@PathVariable("userId") Long userId);

    @GetMapping("/users/{userId}/info")
    R<UserInfo> getUserInfo(@PathVariable("userId") Long userId);

    @PostMapping("/users/active-ids")
    R<List<Long>> filterActiveUserIds(@RequestBody List<Long> userIds);

    @GetMapping("/users/by-permission")
    R<List<Long>> listUserIdsByPermission(@RequestParam("permCode") String permCode);

    @GetMapping("/users/{userId}/roles")
    R<List<RoleInfo>> listUserRoles(@PathVariable("userId") Long userId);

    @GetMapping("/depts/{deptId}")
    R<DeptInfo> getDept(@PathVariable("deptId") Long deptId);

    @GetMapping("/depts/tree")
    R<List<DeptInfo>> listDeptTree();

    @GetMapping("/config")
    R<String> getConfig(@RequestParam("key") String key);

    @GetMapping("/dicts/{dictType}")
    R<List<DictItem>> listDictItems(@PathVariable("dictType") String dictType);

    @GetMapping("/portal-users/{portalUserId}")
    R<PortalIdentityInfo> getPortalIdentity(@PathVariable("portalUserId") Long portalUserId);

    @GetMapping("/tenants/{tenantId}/active")
    R<Boolean> isTenantActive(@PathVariable("tenantId") Long tenantId);

    @PostMapping("/files/query")
    R<List<FileInfo>> queryFiles(@RequestBody FileQueryRequest request);

    @GetMapping("/files/{fileId}")
    R<FileInfo> getFile(@PathVariable("fileId") Long fileId);

    @PostMapping("/files/bind")
    R<Integer> bindFiles(@RequestBody FileBindRequest request);

    @PostMapping("/files/register-private")
    R<Long> registerPrivateFile(@RequestBody PrivateFileCreateRequest request);

    @Data
    class UserInfo {
        private Long userId;
        private String userName;
        private String nickName;
        private String email;
        private Long deptId;
        private String deptName;
        private String status;
    }

    @Data
    class RoleInfo {
        private Long roleId;
        private String roleKey;
        private String roleName;
        private Integer dataScope;
        private String dsScope;
    }

    @Data
    class DeptInfo {
        private Long deptId;
        private Long parentId;
        private String deptName;
        private String ancestors;
        private Long leaderUserId;
        private String leader;
        private String status;
    }

    @Data
    class DictItem {
        private String dictValue;
        private String dictLabel;
    }

    @Data
    class PortalIdentityInfo {
        private Long portalUserId;
        private Long tenantId;
        private Long customerId;
        private Long contactId;
        private String userType;
        private String refBizType;
        private Integer sessionVersion;
        private String status;
        private String tenantStatus;
        private Boolean tenantActive;
    }

    @Data
    class FileInfo {
        private Long fileId;
        private String fileName;
        private String fileType;
        private Long fileSize;
        private String storagePath;
        private String storageBucket;
        private String storageType;
        private String objectKey;
        private String fileHash;
        private String accessType;
        private String bizType;
        private String bizId;
        private String uploaderId;
        private Long portalOwnerId;
        private LocalDateTime createTime;
    }

    @Data
    class FileQueryRequest {
        private String bizType;
        private String bizId;
        private List<Long> fileIds;
        private String accessType;
        private String createBy;
        private Long portalOwnerId;
        private Boolean requireNoPortalOwner;
        private Boolean requirePortalOwner;
    }

    @Data
    class FileBindRequest {
        private String bizType;
        private String bizId;
        private List<Long> fileIds;
        private String operatorName;
        private String expectedBizType;
        private Long portalOwnerId;
        private String accessType;
    }

    @Data
    class PrivateFileCreateRequest {
        private String fileName;
        private String storagePath;
        private String url;
        private String storageType;
        private String storageBucket;
        private String objectKey;
        private Long fileSize;
        private String fileType;
        private String fileHash;
        private String bizType;
        private String bizId;
        private String uploaderId;
        private String remark;
    }
}
