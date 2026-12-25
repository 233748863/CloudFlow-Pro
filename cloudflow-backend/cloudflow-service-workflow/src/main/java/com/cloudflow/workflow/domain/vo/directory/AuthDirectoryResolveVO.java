package com.cloudflow.workflow.domain.vo.directory;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 远程调用 cloudflow-auth /inner/auth/users/resolve 的响应对象。
 */
@Data
public class AuthDirectoryResolveVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<DirectoryUserVO> users;
    private List<DirectoryDeptVO> depts;
    private List<DirectoryRoleVO> roles;
    private List<String> userRoleKeys;
    private Boolean admin;

    @Data
    public static class DirectoryUserVO implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long userId;
        private Long tenantId;
        private Long deptId;
        private String deptName;
        private String userName;
        private String nickName;
        private String email;
        private String phonenumber;
        private String avatar;
        private String status;
        private Integer deleted;

        public String displayName() {
            if (nickName != null && !nickName.isBlank()) {
                return nickName;
            }
            if (userName != null && !userName.isBlank()) {
                return userName;
            }
            return userId != null ? "用户" + userId : "";
        }

        public boolean isActive() {
            return "0".equals(status) && (deleted == null || deleted == 0);
        }
    }

    @Data
    public static class DirectoryDeptVO implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long deptId;
        private Long tenantId;
        private Long parentId;
        private String ancestors;
        private String deptName;
        private Long leaderUserId;
        private String status;
    }

    @Data
    public static class DirectoryRoleVO implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long roleId;
        private Long tenantId;
        private String roleName;
        private String roleKey;
        private String status;
    }
}
