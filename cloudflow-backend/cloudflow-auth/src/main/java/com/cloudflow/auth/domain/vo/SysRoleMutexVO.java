package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色互斥规则视图。
 */
@Data
public class SysRoleMutexVO {
    private Long id;
    private Long tenantId;
    private Long roleId1;
    private String roleName1;
    private Long roleId2;
    private String roleName2;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
