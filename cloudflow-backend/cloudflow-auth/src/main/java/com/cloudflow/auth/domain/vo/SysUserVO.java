package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户管理列表与详情视图（不含密码密文）。
 */
@Data
public class SysUserVO {
    private Long userId;
    private Long deptId;
    private String deptName;
    private String userName;
    private String nickName;
    private String email;
    private String phonenumber;
    private String sex;
    private String avatar;
    private String status;
    private Integer version;
    private String pwdResetRequired;
    private String loginIp;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime loginDate;
    private Long tenantId;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String remark;
    private String role;
    private List<Long> roleIds;
    private List<String> roleNames;
    private List<Long> postIds;
    private List<String> postNames;
}
