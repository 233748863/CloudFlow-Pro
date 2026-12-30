package com.cloudflow.auth.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户敏感联系方式受控明文视图（仅经权限校验与审计留痕后返回）。
 */
@Data
public class SysUserSensitiveVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String phonenumber;
    private String email;
}
