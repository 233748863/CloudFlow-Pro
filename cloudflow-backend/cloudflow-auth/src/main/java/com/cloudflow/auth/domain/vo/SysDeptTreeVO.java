package com.cloudflow.auth.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 部门树节点视图（含服务端聚合人数与日历名称）。
 */
@Data
public class SysDeptTreeVO {
    private Long deptId;
    private Long tenantId;
    private Long parentId;
    private String ancestors;
    private String deptName;
    private Integer orderNum;
    private Long leaderUserId;
    private String leaderName;
    private String phone;
    private String email;
    private Long holidayCalendarId;
    private String holidayCalendarName;
    private Long memberCount;
    private String status;
    private Integer version;
    private List<SysDeptTreeVO> children = new ArrayList<>();
}
