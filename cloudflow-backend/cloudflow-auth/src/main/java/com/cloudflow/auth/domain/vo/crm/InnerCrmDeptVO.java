package com.cloudflow.auth.domain.vo.crm;

import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的部门信息视图。
 */
@Data
public class InnerCrmDeptVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deptId;
    private Long parentId;
    private String deptName;
    private String ancestors;
    private Long leaderUserId;
    private String leader;
    private String status;
}
