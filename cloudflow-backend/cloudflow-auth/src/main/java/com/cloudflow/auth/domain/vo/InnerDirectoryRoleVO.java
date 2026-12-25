package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import lombok.Data;

/**
 * 跨服务目录角色信息视图。
 */
@Data
public class InnerDirectoryRoleVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long roleId;
    private Long tenantId;
    private String roleName;
    private String roleKey;
    private String status;
}
