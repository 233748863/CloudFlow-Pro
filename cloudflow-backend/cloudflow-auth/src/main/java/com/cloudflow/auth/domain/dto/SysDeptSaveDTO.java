package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 部门保存入参。
 */
@Data
public class SysDeptSaveDTO {
    private Long deptId;
    private Long parentId;
    @NotBlank(message = "部门名称不能为空")
    private String deptName;
    private Integer orderNum;
    private Long leaderUserId;
    private Boolean leaderUserIdSpecified;
    private String phone;
    private String email;
    private Long holidayCalendarId;
    private Boolean holidayCalendarIdSpecified;
    private String status;
    private Integer version;
}
