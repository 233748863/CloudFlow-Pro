package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import lombok.Data;

/**
 * 跨服务目录部门信息视图。
 */
@Data
public class InnerDirectoryDeptVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long deptId;
    private Long tenantId;
    private Long parentId;
    private String ancestors;
    private String deptName;
    private Long leaderUserId;
    private String status;
}
