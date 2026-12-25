package com.cloudflow.workflow.domain.dto.approval;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 流程审批中心列表分页查询入参（GET /workflow/tasks）
 */
@Data
public class WfApprovalListQueryDTO {

    /** 视图标签：TODO | DONE | INITIATED | CC */
    private String tab = "TODO";
    private String keyword;
    private String priority;
    private String status;
    private String category;

    @Min(1)
    private Integer pageNum = 1;

    @Min(1)
    @Max(100)
    private Integer pageSize = 20;
}
