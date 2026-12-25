package com.cloudflow.workflow.service;

import com.cloudflow.workflow.domain.WfTaskHistory;
import java.util.Objects;
import java.util.Set;

/**
 * 审批历史归属判定工具（所有统计与列表查询均已下沉至 WfTaskHistoryMapper.xml）。
 */
public final class WorkflowHistoryAttribution {
    public static final Set<String> NON_COMPLETING_ACTIONS = Set.of("AGENT_ASSIST", "AGENT_RETURN");

    private WorkflowHistoryAttribution() {
    }

    public static Long owner(WfTaskHistory history) {
        return history.getOnBehalfOfUserId() == null ? history.getOperatorId() : history.getOnBehalfOfUserId();
    }

    public static boolean countsAsCompletion(WfTaskHistory history) {
        return history != null && owner(history) != null
                && !NON_COMPLETING_ACTIONS.contains(Objects.toString(history.getAction(), ""));
    }
}
