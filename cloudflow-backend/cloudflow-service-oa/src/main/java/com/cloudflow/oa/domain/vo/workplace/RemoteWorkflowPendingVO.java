package com.cloudflow.oa.domain.vo.workplace;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 远程工作流待办摘要内部 Feign 响应对象
 */
@Data
public class RemoteWorkflowPendingVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int pendingCount;
    private int overdueCount;
    private List<WorkplaceOverviewVO.QuickTaskItem> items;
}
