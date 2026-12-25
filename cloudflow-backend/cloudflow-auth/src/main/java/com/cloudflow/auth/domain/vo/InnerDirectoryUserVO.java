package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import lombok.Data;

/**
 * 跨服务目录用户信息视图（不含密码等敏感列）。
 */
@Data
public class InnerDirectoryUserVO implements Serializable {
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
}
