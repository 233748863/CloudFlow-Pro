package com.cloudflow.auth.domain.dto;

import java.util.List;
import lombok.Data;

public final class InnerAuthReferenceRequests {

    private InnerAuthReferenceRequests() {
    }

    @Data
    public static class UserIdsReq {
        private Long tenantId;
        private List<Long> userIds;
        private List<Long> deptIds;
        private boolean includeInactive;
    }

    @Data
    public static class RoleUsersReq {
        private Long tenantId;
        private List<String> roleKeys;
        private Long deptId;
        private Long userId;
    }

    @Data
    public static class DeptQueryReq {
        private Long tenantId;
        private boolean onlyActive;
        private Long deptId;
        private List<Long> deptIds;
    }

    @Data
    public static class PermissionUsersReq {
        private Long tenantId;
        private String permission;
        private Long deptId;
        private Long userId;
        private boolean includeAdmin = true;
        private boolean requireActiveDept;
    }

    @Data
    public static class ContactSearchReq {
        private Long tenantId;
        private Long deptId;
        private List<Long> deptIds;
        private String keyword;
        private int offset;
        private int limit;
    }

    @Data
    public static class FileInsertReq {
        private Long tenantId;
        private String fileName;
        private String filePath;
        private String url;
        private Long fileSize;
        private String fileType;
        private String fileHash;
        private String createBy;
        private String remark;
    }

    @Data
    public static class FileBizQueryReq {
        private Long tenantId;
        private String fileType;
        private String bizType;
        private String bizId;
        private List<String> bizIds;
        private List<Long> fileIds;
        private String fileHash;
        private String createBy;
        private boolean requireEmptyUrl;
        private boolean requirePrivate;
        private boolean requireNoPortalOwner;
    }

    @Data
    public static class FileCountOwnedReq {
        private Long tenantId;
        private String owner;
        private String fileType;
        private List<Long> fileIds;
    }

    @Data
    public static class FileBindReq {
        private Long tenantId;
        private Long fileId;
        private String fileType;
        private String targetBizType;
        private String targetBizId;
        private String expectedBizType;
        private String expectedBizId;
        private String fileHash;
        private String owner;
        private boolean requirePrivate;
        private boolean requireEmptyUrl = true;
        private boolean requireNoPortalOwner;
        private boolean requireUnbound = true;
    }

    @Data
    public static class FileRetireReq {
        private Long tenantId;
        private Long fileId;
        private String fileType;
        private String bizType;
        private String bizId;
    }

    @Data
    public static class MarkMessageReadReq {
        private Long tenantId;
        private Long receiverId;
        private Long recordId;
    }

    @Data
    public static class FileHashMatchReq {
        private Long tenantId;
        private String fileType;
        private String fileHash;
        private List<Long> fileIds;
    }
}
