package com.cloudflow.workflow.domain.vo.approval;

import java.io.Serializable;
import lombok.Data;

/**
 * 审批中心各分段标签实时角标计数 VO（含待办/已办/我发起/抄送/草稿箱）。
 */
@Data
public class WfApprovalTabCountsVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private long todoCount;
    private long overdueTodoCount;
    private long doneCount;
    private long initiatedCount;
    private long ccCount;
    private long unreadCcCount;
    private long draftCount;
}
