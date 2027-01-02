package com.cloudflow.auth.desktop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 变更 Windows 桌面客户端版本发布状态 DTO（启用 / 停用 / 紧急撤回）。
 */
@Data
public class DesktopReleaseStatusDTO {

    @NotBlank(message = "目标状态不能为空")
    @Size(max = 16, message = "状态长度不能超过 16 字符")
    private String status;

    @NotNull(message = "并发乐观锁版本号不能为空")
    private Integer version;

    @Size(max = 500, message = "变更原因不能超过 500 字符")
    private String reason;
}
