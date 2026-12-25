package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 跨服务批量解析组织/用户/角色聚合视图。
 */
@Data
public class InnerUserResolveVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<InnerDirectoryUserVO> users;
    private List<InnerDirectoryDeptVO> depts;
    private List<InnerDirectoryRoleVO> roles;
    private List<String> userRoleKeys;
    private Boolean admin;
}
