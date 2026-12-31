package com.cloudflow.workflow.engine.core;

import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 流程实例 10 态严格状态机（杜绝非法状态跃迁）。
 */
@Component
public class InstanceStateMachine {

    private final Map<InstanceStatus, Set<InstanceStatus>> transitions = new EnumMap<>(InstanceStatus.class);

    public InstanceStateMachine() {
        transitions.put(InstanceStatus.RUNNING, EnumSet.of(
                InstanceStatus.PAUSED,
                InstanceStatus.PASSED,
                InstanceStatus.AUTO_PASSED,
                InstanceStatus.REJECTED,
                InstanceStatus.WITHDRAWN,
                InstanceStatus.TERMINATED,
                InstanceStatus.INVALIDATED,
                InstanceStatus.CANCELLED,
                InstanceStatus.FAILED
        ));
        transitions.put(InstanceStatus.PAUSED, EnumSet.of(
                InstanceStatus.RUNNING,
                InstanceStatus.TERMINATED,
                InstanceStatus.INVALIDATED,
                InstanceStatus.CANCELLED
        ));
        transitions.put(InstanceStatus.FAILED, EnumSet.of(
                InstanceStatus.RUNNING,
                InstanceStatus.TERMINATED,
                InstanceStatus.INVALIDATED,
                InstanceStatus.CANCELLED
        ));
    }

    public boolean canTransition(InstanceStatus from, InstanceStatus to) {
        if (from == null || to == null) {
            return false;
        }
        Set<InstanceStatus> allowed = transitions.get(from);
        return allowed != null && allowed.contains(to);
    }

    public void assertTransition(String currentCode, InstanceStatus target) {
        InstanceStatus current = InstanceStatus.parse(currentCode);
        if (current == null || !canTransition(current, target)) {
            throw WorkflowException.invalidState(
                    "流程当前状态为「" + (current != null ? current.getLabel() : currentCode)
                            + "」，不允许流转至「" + target.getLabel() + "」");
        }
    }
}
