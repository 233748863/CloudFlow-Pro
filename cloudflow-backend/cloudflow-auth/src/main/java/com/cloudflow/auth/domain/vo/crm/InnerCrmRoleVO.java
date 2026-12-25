package com.cloudflow.auth.domain.vo.crm;

import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的角色信息视图。
 */
@Data
public class InnerCrmRoleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long roleId;
    private String roleKey;
    private String roleName;
    private Integer dataScope;
    private String dsScope;
}
