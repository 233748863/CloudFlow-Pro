package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 切换租户响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SwitchTenantVO {
    private String token;
    private Long tenantId;
    private String tenantCode;
    private String message;
}
