package com.cloudflow.auth.automation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 自动化规则状态切换入参（DRAFT / ACTIVE / PAUSED）。
 */
@Data
public class AutoRuleStatusDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "目标状态不能为空")
    private String status;

    private Integer version;
}
