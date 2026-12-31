package com.cloudflow.workflow.engine.executor;

import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfCopyRecord;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.participant.ParticipantResolver;
import com.cloudflow.workflow.mapper.WfCopyRecordMapper;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 抄送节点执行器（仅写 wf_copy_record，不冗余落 form_data，读取时统一走服务端权限裁剪）。
 */
@Component
@RequiredArgsConstructor
public class CcNodeExecutor implements NodeExecutor {

    private final ParticipantResolver participantResolver;
    private final WfCopyRecordMapper copyRecordMapper;
    private final WorkflowNotificationService notificationService;

    @Override
    public NodeType supportedType() {
        return NodeType.CC;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        WfInstance instance = ctx.getInstance();
        Set<Long> targets = new LinkedHashSet<>(participantResolver.resolve(
                instance.getTenantId(), node, instance.getStartUserId(), instance.getStartDeptId(),
                ctx.mergedVariables(), ctx.getInitiatorSelected(), ctx.getGovernance()));
        Object extraCc = ctx.getEngineState().get("extraCcUserIds");
        if (extraCc instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Number n) {
                    targets.add(n.longValue());
                }
            }
        }
        LocalDateTime now = LocalDateTime.now();
        for (Long uid : targets) {
            WfCopyRecord record = new WfCopyRecord();
            record.setTenantId(instance.getTenantId());
            record.setInstanceId(instance.getInstanceId());
            record.setProcessKey(instance.getProcessKey());
            record.setTitle(instance.getTitle());
            record.setNodeKey(node.getId());
            record.setNodeName(node.getTitle());
            record.setStartUserId(instance.getStartUserId());
            record.setStartUserName(instance.getStartUserName());
            record.setUserId(uid);
            record.setIsRead(0);
            record.setCreateTime(now);
            copyRecordMapper.insertIgnore(record);
        }
        if (!targets.isEmpty()) {
            ctx.getWsNotifyUsers().addAll(targets);
            notificationService.sendInAppNotification(
                    instance.getTenantId(), targets,
                    "抄送知会：" + instance.getTitle(),
                    "流程「" + instance.getProcessName() + "」在节点「" + node.getTitle() + "」抄送给您",
                    MessageCategory.CC, instance.getInstanceId(),
                    "/workflow/tasks?tab=CC&instanceId=" + instance.getInstanceId(),
                    List.of(MessageChannelType.INTERNAL));
        }
        return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
    }
}
