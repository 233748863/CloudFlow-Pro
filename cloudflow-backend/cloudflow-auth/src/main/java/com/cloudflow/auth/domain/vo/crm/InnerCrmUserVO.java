package com.cloudflow.auth.domain.vo.crm;

import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的用户基础信息视图。
 */
@Data
public class InnerCrmUserVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String userName;
    private String nickName;
    private String email;
    private Long deptId;
    private String deptName;
    private String status;
}
