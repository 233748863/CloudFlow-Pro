package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色列表与详情视图对象。
 */
@Data
public class SysRoleVO {
    private Long roleId;
    private Long tenantId;
    private String roleName;
    private String roleKey;
    private Integer roleSort;
    private String status;
    private Integer dsType;
    private String dsScope;
    private List<Long> menuIds;
    private String createBy;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private Integer version;
}
