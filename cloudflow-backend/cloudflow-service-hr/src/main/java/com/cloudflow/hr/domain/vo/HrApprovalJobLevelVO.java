package com.cloudflow.hr.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 审批流按用户查询员工职级映射 VO。
 */
@Data
@Schema(name = "HrApprovalJobLevelVO", description = "审批流员工职级映射 VO")
public class HrApprovalJobLevelVO {

    private Long tenantId;
    private Long userId;
    private Long employeeId;
    private Long jobLevelId;
}
