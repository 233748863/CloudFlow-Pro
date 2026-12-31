package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.event.UserDisabledEvent;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.workflow.domain.entity.WfAlert;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.enums.AlertCategory;
import com.cloudflow.workflow.mapper.WfAlertMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 账号停用事件消费者：释放被停用账号的待办任务并生成管理员改派告警。
 */
@Component
@RequiredArgsConstructor
public class UserDisabledEventConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final WfTaskMapper taskMapper;
    private final WfTaskCandidateMapper candidateMapper;
    private final WfAlertMapper alertMapper;

    @Override
    public String eventType() {
        return "USER_DISABLED";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        UserDisabledEvent event = objectMapper.readValue(envelope.getPayload(), UserDisabledEvent.class);
        if (event.getUserId() == null) {
            return;
        }
        Long tenantId = envelope.getTenantId() != null ? envelope.getTenantId() : 100000L;
        Long userId = event.getUserId();
        candidateMapper.cancelPendingByUser(tenantId, userId);

        List<WfTask> todos = taskMapper.selectTodoByAssignee(tenantId, userId);
        for (WfTask task : todos) {
            task.setDisabledFromUserId(userId);
            task.setDisabledReleaseVer((task.getDisabledReleaseVer() == null ? 0 : task.getDisabledReleaseVer()) + 1);
            taskMapper.updateById(task);

            String dedup = "USER_DISABLED:" + task.getTaskId() + ":" + userId;
            if (alertMapper.selectByDedupKey(tenantId, dedup) == null) {
                WfAlert alert = new WfAlert();
                alert.setTenantId(tenantId);
                alert.setAlertCategory(AlertCategory.ENGINE_ANOMALY.name());
                alert.setAlertCode("ASSIGNEE_DISABLED");
                alert.setSeverity("WARN");
                alert.setInstanceId(task.getInstanceId());
                alert.setTaskId(task.getTaskId());
                alert.setNodeKey(task.getNodeKey());
                alert.setNodeName(task.getNodeName());
                alert.setAssigneeId(userId);
                alert.setAssigneeName(task.getAssigneeName());
                alert.setSummary("待办审批人账号已停用，请在监控中心人工改派");
                alert.setDedupKey(dedup);
                alert.setResolvedFlag(0);
                alert.setAlertTime(LocalDateTime.now());
                alertMapper.insert(alert);
            }
        }
    }
}
