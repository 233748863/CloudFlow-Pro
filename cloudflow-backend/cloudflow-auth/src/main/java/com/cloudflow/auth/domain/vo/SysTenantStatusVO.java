package com.cloudflow.auth.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户运营状态 VO（网关侧 TenantStatusChecker 解析使用）。
 *
 * <p>对应 {@code GET /inner/auth/tenant/status/{tenantId}} 内部接口出参。
 */
@Data
@Schema(name = "SysTenantStatusVO", description = "租户运营状态 VO")
public class SysTenantStatusVO {

    @Schema(description = "是否可用")
    private Boolean available;

    @Schema(description = "是否处于到期只读宽限期")
    private Boolean readOnly;

    @Schema(description = "原因 OK/NOT_FOUND/DISABLED/EXPIRED/EXPIRED_READONLY")
    private String reason;

    @Schema(description = "只读宽限截止时间")
    private LocalDateTime graceUntil;

    public static SysTenantStatusVO of(Boolean available, String reason) {
        SysTenantStatusVO vo = new SysTenantStatusVO();
        vo.setAvailable(available);
        vo.setReadOnly(Boolean.FALSE);
        vo.setReason(reason);
        return vo;
    }

    public static SysTenantStatusVO readOnly(String reason, LocalDateTime graceUntil) {
        SysTenantStatusVO vo = new SysTenantStatusVO();
        vo.setAvailable(Boolean.TRUE);
        vo.setReadOnly(Boolean.TRUE);
        vo.setReason(reason);
        vo.setGraceUntil(graceUntil);
        return vo;
    }
}
